package com.pawcare.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class StayAndReportServiceTest {

  private static final String TODAY = "2026-12-20";

  private StayRepository stayRepository;
  private RescheduleLogRepository rescheduleLogRepository;
  private StayService stayService;
  private ReportService reportService;

  @BeforeEach
  void setUp() {
    stayRepository = mock(StayRepository.class);
    rescheduleLogRepository = mock(RescheduleLogRepository.class);
    stayService = new StayService(stayRepository, rescheduleLogRepository, TODAY);
    reportService = new ReportService(stayRepository);
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleLogRepository.save(any(RescheduleLog.class)))
        .thenAnswer(inv -> inv.getArgument(0));
  }

  private Stay makeStay(
      Long id,
      String petName,
      KennelType kennelType,
      String checkInDate,
      int nights,
      StayStatus status) {
    Stay stay = new Stay();
    stay.setId(id);
    stay.setPetName(petName);
    stay.setOwnerName("Owner");
    stay.setKennelType(kennelType);
    stay.setCheckInDate(LocalDate.parse(checkInDate));
    stay.setNights(nights);
    stay.setTotalPrice(kennelType.getPricePerNight() * nights);
    stay.setStatus(status);
    return stay;
  }

  @Test
  void listStays_trimsPetNameAndRejectsInvalidStatus() {
    stayService.listStays(" milo ", "BOOKED");
    verify(stayRepository).search("milo", StayStatus.BOOKED);

    ApiException ex =
        assertThrows(ApiException.class, () -> stayService.listStays(null, "UNKNOWN"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void createStay_checksCapacitySeparatelyPerKennelType() {
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.parse("2026-12-26"), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);

    ApiException ex =
        assertThrows(
            ApiException.class,
            () ->
                stayService.createStay(
                    new CreateStayRequest("Cun", "Anh", "SMALL", "2026-12-26", 1)));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void cancelStay_blocksNonBookedAndNotFound() {
    Stay booked = makeStay(1L, "Milo", KennelType.SMALL, "2026-12-25", 2, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(booked));
    Stay cancelled = stayService.cancelStay(1L);
    assertEquals(StayStatus.CANCELLED, cancelled.getStatus());

    when(stayRepository.findById(1L)).thenReturn(Optional.of(cancelled));
    ApiException conflict = assertThrows(ApiException.class, () -> stayService.cancelStay(1L));
    assertEquals(HttpStatus.CONFLICT, conflict.getStatus());

    when(stayRepository.findById(999L)).thenReturn(Optional.empty());
    ApiException notFound = assertThrows(ApiException.class, () -> stayService.cancelStay(999L));
    assertEquals(HttpStatus.NOT_FOUND, notFound.getStatus());
  }

  @Test
  void rescheduleStay_calculatesFeesAndValidatesRules() {
    // >= 3 days before (2026-12-25 vs 2026-12-20 -> 5 days) => fee 0
    Stay milo = makeStay(1L, "Milo", KennelType.SMALL, "2026-12-25", 2, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(milo));
    RescheduleResponse r0 = stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-27"));
    assertEquals(0, r0.fee());
    assertEquals(1, r0.stay().getRescheduleCount());

    // 1-2 days before (2026-12-22 vs 2026-12-20 -> 2 days) => 15% of 600,000 = 90,000
    Stay bong = makeStay(2L, "Bong", KennelType.SMALL, "2026-12-22", 3, StayStatus.BOOKED);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    RescheduleResponse r15 = stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-29"));
    assertEquals(90_000, r15.fee());

    // 0 days before (2026-12-20 vs 2026-12-20 -> 0 days) => 30% of 500,000 = 150,000
    Stay lucky = makeStay(3L, "Lucky", KennelType.LARGE, "2026-12-20", 2, StayStatus.BOOKED);
    when(stayRepository.findById(3L)).thenReturn(Optional.of(lucky));
    RescheduleResponse r30 = stayService.rescheduleStay(3L, new RescheduleRequest("2026-12-23"));
    assertEquals(150_000, r30.fee());

    // Invalid calendar date => 400
    ApiException badDate =
        assertThrows(
            ApiException.class,
            () -> stayService.rescheduleStay(1L, new RescheduleRequest("2026-02-31")));
    assertEquals(HttpStatus.BAD_REQUEST, badDate.getStatus());

    // Past checkInDate => 409
    Stay gau = makeStay(12L, "Gau", KennelType.LARGE, "2026-12-18", 3, StayStatus.BOOKED);
    when(stayRepository.findById(12L)).thenReturn(Optional.of(gau));
    ApiException past =
        assertThrows(
            ApiException.class,
            () -> stayService.rescheduleStay(12L, new RescheduleRequest("2026-12-23")));
    assertEquals(HttpStatus.CONFLICT, past.getStatus());

    // 3rd reschedule => 409
    Stay tom = makeStay(10L, "Tom", KennelType.SMALL, "2026-12-24", 2, StayStatus.BOOKED);
    tom.setRescheduleCount(2);
    when(stayRepository.findById(10L)).thenReturn(Optional.of(tom));
    ApiException limit =
        assertThrows(
            ApiException.class,
            () -> stayService.rescheduleStay(10L, new RescheduleRequest("2026-12-29")));
    assertEquals(HttpStatus.CONFLICT, limit.getStatus());
  }

  @Test
  void completeStay_validatesCheckInDateAndLoyaltyCode() {
    // Future checkInDate => 409
    Stay milo = makeStay(1L, "Milo", KennelType.SMALL, "2026-12-25", 2, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(milo));
    ApiException early =
        assertThrows(
            ApiException.class,
            () -> stayService.completeStay(1L, new CompleteStayRequest(null)));
    assertEquals(HttpStatus.CONFLICT, early.getStatus());

    // 1 night with PAW10 => 400
    Stay coco = makeStay(13L, "Coco", KennelType.SMALL, "2026-12-18", 1, StayStatus.BOOKED);
    when(stayRepository.findById(13L)).thenReturn(Optional.of(coco));
    ApiException oneNight =
        assertThrows(
            ApiException.class,
            () -> stayService.completeStay(13L, new CompleteStayRequest("PAW10")));
    assertEquals(HttpStatus.BAD_REQUEST, oneNight.getStatus());

    // Invalid loyalty code => 400
    Stay lucky = makeStay(3L, "Lucky", KennelType.LARGE, "2026-12-20", 2, StayStatus.BOOKED);
    when(stayRepository.findById(3L)).thenReturn(Optional.of(lucky));
    ApiException badCode =
        assertThrows(
            ApiException.class,
            () -> stayService.completeStay(3L, new CompleteStayRequest("BADCODE")));
    assertEquals(HttpStatus.BAD_REQUEST, badCode.getStatus());

    // PAW10 capped at 100,000 (Rex: 1,250,000 * 10% = 125,000 -> 100,000)
    Stay rex = makeStay(14L, "Rex", KennelType.LARGE, "2026-12-16", 5, StayStatus.BOOKED);
    when(stayRepository.findById(14L)).thenReturn(Optional.of(rex));
    Stay completedRex = stayService.completeStay(14L, new CompleteStayRequest("PAW10"));
    assertEquals(100_000, completedRex.getDiscount());
    assertEquals(1_150_000, completedRex.getFinalAmount());
    assertEquals(LocalDate.parse(TODAY), completedRex.getCompletedDate());
    assertEquals(StayStatus.COMPLETED, completedRex.getStatus());
  }

  @Test
  void dailyReport_aggregatesCapacityAndCompletedDateRevenue() {
    Stay mochi = makeStay(18L, "Mochi", KennelType.SMALL, "2026-12-17", 2, StayStatus.COMPLETED);
    mochi.setTotalFee(60_000);
    mochi.setDiscount(40_000);
    mochi.setFinalAmount(420_000);
    mochi.setCompletedDate(LocalDate.parse("2026-12-19"));

    Stay bo = makeStay(19L, "Bo", KennelType.LARGE, "2026-12-18", 1, StayStatus.COMPLETED);
    bo.setFinalAmount(250_000);
    bo.setCompletedDate(LocalDate.parse("2026-12-19"));

    LocalDate d = LocalDate.parse("2026-12-19");
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            d, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            d, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.findByCompletedDateAndStatusOrderByIdAsc(d, StayStatus.COMPLETED))
        .thenReturn(List.of(mochi, bo));

    DailyReportResponse report = reportService.getDailyReport("2026-12-19");
    assertEquals(1L, report.smallCapacity().used());
    assertEquals(3L, report.smallCapacity().available());
    assertEquals(1L, report.largeCapacity().used());
    assertEquals(3L, report.largeCapacity().available());
    assertEquals(2, report.completedCount());
    assertEquals(650_000L, report.grossRevenue());
    assertEquals(60_000L, report.totalRescheduleFee());
    assertEquals(40_000L, report.totalDiscount());
    assertEquals(670_000L, report.netRevenue());

    ApiException badDate =
        assertThrows(ApiException.class, () -> reportService.getDailyReport(""));
    assertEquals(HttpStatus.BAD_REQUEST, badDate.getStatus());
  }
}
