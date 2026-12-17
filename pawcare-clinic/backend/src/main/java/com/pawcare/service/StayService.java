package com.pawcare.service;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StayService {

  public static final int MAX_CAPACITY_PER_TYPE = 4;
  private static final int MAX_RESCHEDULE_COUNT = 2;
  private static final int MAX_NIGHTS = 30;
  private static final String LOYALTY_CODE_PAW10 = "PAW10";
  private static final int MAX_PAW10_DISCOUNT = 100_000;

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final LocalDate today;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      @Value("${pawcare.today:2026-12-20}") String configuredToday) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.today = DateParser.parseStrict(configuredToday, "pawcare.today");
  }

  public List<Stay> listStays(String petName, String rawStatus) {
    String normalizedPetName =
        (petName == null || petName.trim().isEmpty()) ? null : petName.trim();
    StayStatus status = parseOptionalStatus(rawStatus);
    return stayRepository.search(normalizedPetName, status);
  }

  @Transactional
  public Stay createStay(CreateStayRequest req) {
    if (req == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    String petName = requireNonBlank(req.petName(), "petName");
    String ownerName = requireNonBlank(req.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(req.kennelType());
    LocalDate checkInDate = DateParser.parseStrict(req.checkInDate(), "checkInDate");
    if (checkInDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "checkInDate cannot be earlier than system date " + today);
    }
    if (req.nights() == null || req.nights() < 1 || req.nights() > MAX_NIGHTS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and 30");
    }

    ensureCapacityAvailable(checkInDate, kennelType);

    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(req.nights());
    stay.setTotalPrice(kennelType.getPricePerNight() * req.nights());
    stay.setStatus(StayStatus.BOOKED);
    return stayRepository.save(stay);
  }

  @Transactional
  public Stay cancelStay(Long stayId) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled");
    }
    stay.setStatus(StayStatus.CANCELLED);
    return stayRepository.save(stay);
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long stayId, RescheduleRequest req) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be rescheduled");
    }
    if (stay.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit (2) reached");
    }
    String rawNewDate = req == null ? null : req.newDate();
    LocalDate newDate = DateParser.parseStrict(rawNewDate, "newDate");
    if (newDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate cannot be earlier than system date " + today);
    }
    if (newDate.equals(stay.getCheckInDate())) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate must be different from current checkInDate");
    }

    long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());
    if (daysBefore < 0) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Cannot reschedule a stay whose checkInDate is in the past");
    }

    ensureCapacityAvailable(newDate, stay.getKennelType());

    int fee = calculateRescheduleFee(daysBefore, stay.getTotalPrice());
    LocalDate oldDate = stay.getCheckInDate();

    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(stay.getRescheduleCount() + 1);
    stay.setTotalFee(stay.getTotalFee() + fee);
    stayRepository.save(stay);

    rescheduleLogRepository.save(
        new RescheduleLog(stay.getId(), oldDate, newDate, (int) daysBefore, fee, today));
    List<RescheduleLog> history = rescheduleLogRepository.findByStayIdOrderByIdAsc(stay.getId());
    return new RescheduleResponse(stay, fee, history);
  }

  public List<RescheduleLog> getRescheduleHistory(Long stayId) {
    findStayOrThrow(stayId);
    return rescheduleLogRepository.findByStayIdOrderByIdAsc(stayId);
  }

  @Transactional
  public Stay completeStay(Long stayId, CompleteStayRequest req) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be completed");
    }
    if (stay.getCheckInDate().isAfter(today)) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Cannot complete a stay before its checkInDate (" + stay.getCheckInDate() + ")");
    }

    int discount = 0;
    String rawCode = req == null ? null : req.loyaltyCode();
    if (rawCode != null && !rawCode.trim().isEmpty()) {
      String code = rawCode.trim();
      if (!LOYALTY_CODE_PAW10.equals(code)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode: " + code);
      }
      if (stay.getNights() < 2) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST, "Loyalty code PAW10 requires at least 2 nights");
      }
      long calculated = Math.round(stay.getTotalPrice() * 0.10);
      discount = (int) Math.min(MAX_PAW10_DISCOUNT, calculated);
    }

    int finalAmount = stay.getTotalPrice() + stay.getTotalFee() - discount;
    stay.setDiscount(discount);
    stay.setFinalAmount(finalAmount);
    stay.setCompletedDate(today);
    stay.setStatus(StayStatus.COMPLETED);
    return stayRepository.save(stay);
  }

  private Stay findStayOrThrow(Long stayId) {
    return stayRepository
        .findById(stayId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + stayId));
  }

  private void ensureCapacityAvailable(LocalDate date, KennelType kennelType) {
    long used =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, kennelType, StayStatus.BOOKED);
    if (used >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          kennelType + " kennel is at full capacity (4) on " + date);
    }
  }

  private int calculateRescheduleFee(long daysBefore, int totalPrice) {
    if (daysBefore >= 3) {
      return 0;
    }
    if (daysBefore >= 1) {
      return (int) Math.round(totalPrice * 0.15);
    }
    return (int) Math.round(totalPrice * 0.30);
  }

  private StayStatus parseOptionalStatus(String rawStatus) {
    if (rawStatus == null || rawStatus.trim().isEmpty()) {
      return null;
    }
    try {
      return StayStatus.valueOf(rawStatus.trim());
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Invalid status: must be BOOKED, CANCELLED, or COMPLETED");
    }
  }

  private KennelType parseKennelType(String rawKennelType) {
    String value = requireNonBlank(rawKennelType, "kennelType");
    try {
      return KennelType.valueOf(value);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid kennelType: must be SMALL or LARGE");
    }
  }

  private String requireNonBlank(String value, String fieldName) {
    if (value == null || value.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required");
    }
    return value.trim();
  }
}
