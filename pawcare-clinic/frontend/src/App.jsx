import { useEffect, useState } from "react";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

function formatVnd(amount) {
  return `${Number(amount || 0).toLocaleString("vi-VN")} VND`;
}

async function apiRequest(url, options = {}) {
  const response = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(data.error || `Request failed (${response.status})`);
  }
  return data;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [statusFilter, setStatusFilter] = useState("");
  const [petNameFilter, setPetNameFilter] = useState("");
  const [reportDate, setReportDate] = useState("2026-12-26");
  const [report, setReport] = useState(null);
  const [banner, setBanner] = useState(null);

  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState("");

  const [completeTarget, setCompleteTarget] = useState(null);
  const [loyaltyCode, setLoyaltyCode] = useState("");

  const [historyTarget, setHistoryTarget] = useState(null);
  const [historyLogs, setHistoryLogs] = useState([]);

  async function loadStays(petName = petNameFilter, status = statusFilter) {
    const params = new URLSearchParams();
    if (petName.trim()) params.set("petName", petName);
    if (status) params.set("status", status);
    const query = params.toString();
    const data = await apiRequest(`/api/stays${query ? `?${query}` : ""}`);
    setStays(data);
  }

  async function loadReport(dateValue = reportDate) {
    const data = await apiRequest(
      `/api/reports/daily?date=${encodeURIComponent(dateValue)}`
    );
    setReport(data);
  }

  useEffect(() => {
    apiRequest("/api/health")
      .then((data) => setToday(data.today || "2026-12-20"))
      .catch(() =>
        setBanner({ type: "err", text: "Chưa kết nối được Backend tại cổng 8080." })
      );

    loadStays("", "").catch((err) => setBanner({ type: "err", text: err.message }));
    loadReport("2026-12-26").catch(() => {});
  }, []);

  async function handleCreateStay(e) {
    e.preventDefault();
    try {
      const created = await apiRequest("/api/stays", {
        method: "POST",
        body: JSON.stringify({
          ...form,
          nights: Number(form.nights),
        }),
      });
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} cho ${created.petName} (${formatVnd(created.totalPrice)}).`,
      });
      setForm(INITIAL_FORM);
      await Promise.all([loadStays(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleFilter() {
    try {
      await loadStays();
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancel(stay) {
    try {
      const updated = await apiRequest(`/api/stays/${stay.id}/cancel`, {
        method: "POST",
      });
      setBanner({
        type: "ok",
        text: `Đã huỷ đơn #${updated.id} (${updated.petName}).`,
      });
      await Promise.all([loadStays(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleRescheduleSubmit(e) {
    e.preventDefault();
    if (!rescheduleTarget) return;
    try {
      const result = await apiRequest(`/api/stays/${rescheduleTarget.id}/reschedule`, {
        method: "POST",
        body: JSON.stringify({ newDate: rescheduleDate }),
      });
      setBanner({
        type: "ok",
        text: `Đã đổi lịch đơn #${result.stay.id} sang ${result.stay.checkInDate}. Phí lần này: ${formatVnd(result.fee)}.`,
      });
      setHistoryTarget(result.stay);
      setHistoryLogs(result.history || []);
      setRescheduleTarget(null);
      setRescheduleDate("");
      await Promise.all([loadStays(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(stay) {
    try {
      const logs = await apiRequest(`/api/stays/${stay.id}/reschedule-history`);
      setHistoryTarget(stay);
      setHistoryLogs(logs);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCompleteSubmit(e) {
    e.preventDefault();
    if (!completeTarget) return;
    try {
      const updated = await apiRequest(`/api/stays/${completeTarget.id}/complete`, {
        method: "POST",
        body: JSON.stringify({ loyaltyCode: loyaltyCode.trim() || null }),
      });
      setBanner({
        type: "ok",
        text: `Đã hoàn tất đơn #${updated.id}. Giảm giá: ${formatVnd(updated.discount)}, Thực thu: ${formatVnd(updated.finalAmount)}.`,
      });
      setCompleteTarget(null);
      setLoyaltyCode("");
      await Promise.all([loadStays(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewReport() {
    try {
      await loadReport(reportDate);
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreateStay}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <div className="filter-row">
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="button" onClick={handleFilter}>
            Lọc
          </button>
        </div>

        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Thú cưng</th>
              <th>Chủ nuôi</th>
              <th>Chuồng</th>
              <th>Ngày nhận</th>
              <th>Số đêm</th>
              <th>Tổng tiền</th>
              <th>Phí đổi</th>
              <th>Số lần đổi</th>
              <th>Giảm / Thực thu</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {stays.length === 0 ? (
              <tr>
                <td colSpan="12">Không có đơn lưu trú phù hợp.</td>
              </tr>
            ) : (
              stays.map((stay) => (
                <tr key={stay.id}>
                  <td>{stay.id}</td>
                  <td>{stay.petName}</td>
                  <td>{stay.ownerName}</td>
                  <td>{stay.kennelType}</td>
                  <td>{stay.checkInDate}</td>
                  <td>{stay.nights}</td>
                  <td>{formatVnd(stay.totalPrice)}</td>
                  <td>{formatVnd(stay.totalFee || 0)}</td>
                  <td>{stay.rescheduleCount || 0}</td>
                  <td>
                    {stay.status === "COMPLETED"
                      ? `-${formatVnd(stay.discount || 0)} / ${formatVnd(stay.finalAmount || 0)}${
                          stay.completedDate ? ` (${stay.completedDate})` : ""
                        }`
                      : "-"}
                  </td>
                  <td>
                    <span className={`badge badge-${stay.status.toLowerCase()}`}>
                      {stay.status}
                    </span>
                  </td>
                  <td className="actions-cell">
                    {stay.status === "BOOKED" && (
                      <>
                        <button
                          type="button"
                          className="secondary small-btn"
                          onClick={() => {
                            setRescheduleTarget(stay);
                            setRescheduleDate(stay.checkInDate);
                            setCompleteTarget(null);
                          }}
                        >
                          Đổi lịch
                        </button>
                        <button
                          type="button"
                          className="secondary small-btn"
                          onClick={() => {
                            setCompleteTarget(stay);
                            setLoyaltyCode("");
                            setRescheduleTarget(null);
                          }}
                        >
                          Hoàn tất
                        </button>
                        <button
                          type="button"
                          className="danger small-btn"
                          onClick={() => handleCancel(stay)}
                        >
                          Huỷ
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      className="secondary small-btn"
                      onClick={() => handleViewHistory(stay)}
                    >
                      Lịch sử
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>

        {rescheduleTarget && (
          <form className="subpanel" onSubmit={handleRescheduleSubmit}>
            <strong>
              Đổi lịch cho đơn #{rescheduleTarget.id} ({rescheduleTarget.petName} — ngày cũ{" "}
              {rescheduleTarget.checkInDate})
            </strong>
            <div className="filter-row" style={{ marginTop: 8, marginBottom: 0 }}>
              <input
                type="date"
                value={rescheduleDate}
                onChange={(e) => setRescheduleDate(e.target.value)}
                required
              />
              <button type="submit">Xác nhận đổi</button>
              <button
                type="button"
                className="secondary"
                onClick={() => setRescheduleTarget(null)}
              >
                Đóng
              </button>
            </div>
          </form>
        )}

        {completeTarget && (
          <form className="subpanel" onSubmit={handleCompleteSubmit}>
            <strong>
              Hoàn tất đơn #{completeTarget.id} ({completeTarget.petName} — {completeTarget.nights}{" "}
              đêm)
            </strong>
            <div className="filter-row" style={{ marginTop: 8, marginBottom: 0 }}>
              <input
                placeholder="Mã ưu đãi (tuỳ chọn, VD: PAW10)"
                value={loyaltyCode}
                onChange={(e) => setLoyaltyCode(e.target.value)}
              />
              <button type="submit">Xác nhận hoàn tất</button>
              <button
                type="button"
                className="secondary"
                onClick={() => setCompleteTarget(null)}
              >
                Đóng
              </button>
            </div>
          </form>
        )}

        {historyTarget && (
          <div className="subpanel">
            <div className="subpanel-header">
              <strong>
                Lịch sử đổi lịch đơn #{historyTarget.id} ({historyTarget.petName})
              </strong>
              <button
                type="button"
                className="secondary small-btn"
                onClick={() => setHistoryTarget(null)}
              >
                Đóng
              </button>
            </div>
            {historyLogs.length === 0 ? (
              <p style={{ margin: "8px 0 0" }}>Đơn này chưa có lần đổi lịch nào.</p>
            ) : (
              <table style={{ marginTop: 8 }}>
                <thead>
                  <tr>
                    <th>Lần</th>
                    <th>Ngày cũ</th>
                    <th>Ngày mới</th>
                    <th>Báo trước (ngày)</th>
                    <th>Phí đổi</th>
                    <th>Ngày thực hiện</th>
                  </tr>
                </thead>
                <tbody>
                  {historyLogs.map((log, idx) => (
                    <tr key={log.id || idx}>
                      <td>{idx + 1}</td>
                      <td>{log.oldDate}</td>
                      <td>{log.newDate}</td>
                      <td>{log.daysBefore}</td>
                      <td>{formatVnd(log.fee)}</td>
                      <td>{log.rescheduledAt}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}
      </div>

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <div className="filter-row">
          <input
            type="date"
            value={reportDate}
            onChange={(e) => setReportDate(e.target.value)}
          />
          <button type="button" onClick={handleViewReport}>
            Xem báo cáo
          </button>
        </div>

        {report && (
          <div className="report-grid">
            <div className="report-box">
              <div className="report-label">Công suất SMALL ({report.date})</div>
              <div className="report-val">
                Đã dùng {report.smallCapacity.used} / {report.smallCapacity.capacity} (Còn trống{" "}
                {report.smallCapacity.available})
              </div>
            </div>
            <div className="report-box">
              <div className="report-label">Công suất LARGE ({report.date})</div>
              <div className="report-val">
                Đã dùng {report.largeCapacity.used} / {report.largeCapacity.capacity} (Còn trống{" "}
                {report.largeCapacity.available})
              </div>
            </div>
            <div className="report-box">
              <div className="report-label">Đơn hoàn tất (COMPLETED)</div>
              <div className="report-val">{report.completedCount} đơn</div>
            </div>
            <div className="report-box">
              <div className="report-label">Doanh thu gốc</div>
              <div className="report-val">{formatVnd(report.grossRevenue)}</div>
            </div>
            <div className="report-box">
              <div className="report-label">Tổng phí đổi lịch</div>
              <div className="report-val">{formatVnd(report.totalRescheduleFee)}</div>
            </div>
            <div className="report-box">
              <div className="report-label">Tổng giảm giá</div>
              <div className="report-val">{formatVnd(report.totalDiscount)}</div>
            </div>
            <div className="report-box">
              <div className="report-label">Doanh thu thực thu</div>
              <div className="report-val">{formatVnd(report.netRevenue)}</div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
