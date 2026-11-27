<template>
  <div class="container-fluid py-2 animate-fade-in appointments-page">
    <div class="d-flex justify-content-between align-items-center mb-4 page-toolbar">
      <h3 class="fw-bold text-theme-main mb-0"><i class="bi bi-calendar-check text-primary me-2"></i>Lịch hẹn khám</h3>
      <div class="row g-2 page-toolbar-actions align-items-center">
        <div class="col-12 col-sm-7">
          <div class="profile-selector shadow-sm rounded-pill bg-theme-card ps-3 pe-2 py-1 border border-theme d-flex align-items-center">
            <i class="bi bi-person-circle text-primary me-2"></i>
            <select class="form-select border-0 bg-transparent fw-semibold text-theme-main profile-select py-0" v-model="selectedProfileId" @change="fetchAppointments" style="box-shadow: none;">
              <option v-for="p in profiles" :key="p.id" :value="p.id" class="bg-theme-card text-theme-main">{{ p.fullName }} ({{ p.profileName }})</option>
            </select>
          </div>
        </div>
        <div class="col-12 col-sm-5">
          <button v-if="canEdit" class="btn btn-primary shadow-sm rounded-pill px-3 py-1.5 fw-bold text-nowrap w-100 d-inline-flex align-items-center justify-content-center" @click="openCreateModal">
            <i class="bi bi-plus-circle me-1"></i> Đặt lịch mới
          </button>
        </div>
      </div>
    </div>

    <div class="row g-4">
      <div class="col-lg-8">
        <div class="bg-theme-card p-4 rounded-4 shadow-sm border border-theme">
          <ul class="nav nav-pills mb-4 bg-theme-light p-1 rounded-pill d-inline-flex border border-theme" role="tablist">
            <li class="nav-item" role="presentation">
              <button class="nav-link rounded-pill px-4 active fw-bold" id="upcoming-tab" data-bs-toggle="pill" data-bs-target="#upcoming" type="button" role="tab">
                Sắp tới ({{ upcoming.length }})
              </button>
            </li>
            <li class="nav-item" role="presentation">
              <button class="nav-link rounded-pill px-4 fw-bold" id="past-tab" data-bs-toggle="pill" data-bs-target="#past" type="button" role="tab">
                Lịch sử ({{ past.length }})
              </button>
            </li>
          </ul>

          <div class="tab-content">
            <div class="tab-pane fade show active" id="upcoming" role="tabpanel">
              <div v-if="loading" class="text-center py-5">
                <div class="spinner-border text-primary" role="status"></div>
              </div>
              
              <div v-else-if="upcoming.length === 0" class="text-center py-5 text-theme-muted bg-theme-light rounded-4 border border-dashed border-theme">
                <i class="bi bi-calendar-x display-4 opacity-25 text-theme-muted"></i>
                <p class="mt-2 mb-0 text-theme-muted">Bạn chưa có lịch hẹn nào sắp tới.</p>
                <button v-if="canEdit" class="btn btn-link text-primary extra-small fw-bold mt-1" @click="openCreateModal">
                  + Đặt lịch hẹn mới ngay
                </button>
              </div>

              <div v-for="item in upcoming" :key="item.id" class="p-3 border-start border-4 border-primary bg-theme-light rounded-3 mb-3 shadow-sm hover-lift border border-theme border-start-4">
                <div class="d-flex justify-content-between align-items-start">
                  <div class="min-width-0 flex-grow-1 me-3">
                    <div class="d-flex align-items-center gap-2 mb-1 flex-wrap">
                      <h6 class="fw-bold mb-0 text-theme-main text-truncate" :title="item.reason">{{ item.reason }}</h6>
                      <span class="badge" :class="item.badgeClass">
                        {{ item.badgeText }}
                      </span>
                      <span class="badge bg-primary-subtle text-primary border border-primary-subtle extra-small fw-semibold">
                        <i class="bi bi-clock me-1"></i>{{ item.timeStr }}
                      </span>
                    </div>
                    <div class="small text-theme-muted text-truncate mb-1" :title="item.location">
                      <i class="bi bi-hospital text-primary me-1"></i> {{ item.location }}
                    </div>
                    <div class="small text-primary fw-bold text-truncate" :title="`BS. ${item.doctor}`">
                      <i class="bi bi-person-badge me-1"></i> BS. {{ item.doctor }}
                    </div>
                  </div>
                  <div class="d-flex flex-column align-items-end flex-shrink-0">
                    <div class="date-badge-box text-center bg-theme-card px-3 py-1.5 rounded-3 border border-theme shadow-xs mb-2">
                      <div class="extra-small text-theme-muted text-uppercase fw-bold">{{ item.weekday }}</div>
                      <div class="fs-5 fw-bold text-primary lh-1 my-0.5">{{ item.day }}</div>
                      <div class="extra-small text-theme-muted">{{ item.monthYear }}</div>
                      <div class="badge bg-primary-subtle text-primary border border-primary-subtle mt-1.5 px-2 extra-small fw-bold">
                        <i class="bi bi-clock me-1"></i>{{ item.timeStr }}
                      </div>
                    </div>
                    <div v-if="canEdit" class="dropdown">
                      <button class="btn btn-sm btn-light bg-theme-light text-theme-main border border-theme rounded-circle" data-bs-toggle="dropdown"><i class="bi bi-three-dots-vertical"></i></button>
                      <ul class="dropdown-menu dropdown-menu-end shadow-lg border border-theme bg-theme-card">
                        <li><button class="dropdown-item text-theme-main" @click="editAppointment(item)"><i class="bi bi-pencil me-2"></i>Sửa</button></li>
                        <li><button class="dropdown-item text-danger" @click="deleteAppointment(item.id)"><i class="bi bi-trash me-2"></i>Xóa</button></li>
                      </ul>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <div class="tab-pane fade" id="past" role="tabpanel">
              <div class="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
                <div class="search-input-wrapper position-relative" style="width: min(100%, 320px);">
                  <i class="bi bi-search position-absolute top-50 start-0 translate-middle-y ms-3 text-theme-muted small"></i>
                  <input
                    type="text"
                    class="form-control form-control-sm bg-theme-light text-theme-main border-theme rounded-pill ps-5 pe-3"
                    v-model="searchQuery"
                    placeholder="Tìm theo lý do, bác sĩ, nơi khám..."
                  />
                </div>
                <small class="text-theme-muted extra-small">
                  Hiển thị {{ filteredPast.length }} / {{ past.length }} lượt khám
                </small>
              </div>

              <div class="table-responsive">
                <table class="table table-hover align-middle">
                  <thead>
                    <tr class="table-dark-custom">
                      <th class="py-3 px-3 text-theme-main">Thời gian khám</th>
                      <th class="text-theme-main">Lý do</th>
                      <th class="text-theme-main">Bác sĩ</th>
                      <th class="text-theme-main">Nơi khám</th>
                      <th class="text-theme-main">Kết luận</th>
                      <th v-if="canEdit"></th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="item in filteredPast" :key="item.id">
                      <td class="py-3 px-3">
                        <div class="fw-bold text-theme-main d-flex align-items-center gap-2">
                          <span>{{ formatDate(item.rawDate) }}</span>
                          <span class="badge bg-primary-subtle text-primary border border-primary-subtle extra-small">
                            <i class="bi bi-clock me-1"></i>{{ item.timeStr }}
                          </span>
                        </div>
                        <small class="text-theme-muted extra-small">{{ item.weekday }}</small>
                      </td>
                      <td class="fw-medium text-theme-main text-truncate" style="max-width: 140px;" :title="item.reason">{{ item.reason }}</td>
                      <td class="small text-theme-main text-truncate" style="max-width: 120px;" :title="item.doctor">{{ item.doctor }}</td>
                      <td class="small text-theme-muted text-truncate" style="max-width: 150px;" :title="item.location">{{ item.location }}</td>
                      <td>
                        <span v-if="item.diagnosis" class="badge bg-theme-light text-theme-main border border-theme fw-normal text-truncate d-inline-block" style="max-width: 150px;" :title="item.diagnosis">
                          {{ item.diagnosis }}
                        </span>
                        <span v-else class="text-theme-muted extra-small italic">Chưa cập nhật</span>
                      </td>
                      <td v-if="canEdit" class="text-end">
                        <button class="btn btn-sm btn-light bg-theme-light text-primary me-1 border border-theme" @click="editAppointment(item)" title="Chỉnh sửa"><i class="bi bi-pencil"></i></button>
                        <button class="btn btn-sm btn-light bg-theme-light text-danger border border-theme" @click="deleteAppointment(item.id)" title="Xóa"><i class="bi bi-trash"></i></button>
                      </td>
                    </tr>
                    <tr v-if="filteredPast.length === 0">
                      <td colspan="6" class="text-center py-5 text-theme-muted italic">
                        <i class="bi bi-clipboard-x display-6 opacity-25 d-block mb-2"></i>
                        {{ searchQuery ? 'Không tìm thấy kết quả phù hợp với từ khóa.' : 'Chưa có dữ liệu lịch sử khám bệnh.' }}
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="col-lg-4">
        <div class="bg-theme-card p-4 rounded-4 shadow-sm border border-theme mb-4" v-if="upcoming.length > 0">
          <div class="d-flex justify-content-between align-items-center mb-3">
            <h6 class="fw-bold text-theme-main mb-0 d-flex align-items-center">
              <i class="bi bi-bell-fill text-warning me-2"></i>Cuộc hẹn gần nhất
            </h6>
            <span class="badge" :class="upcoming[0].badgeClass">
              {{ upcoming[0].badgeText }}
            </span>
          </div>
          <div class="bg-theme-light p-3 rounded-3 border border-theme">
            <h6 class="fw-bold text-primary mb-1 text-truncate" :title="upcoming[0].reason">{{ upcoming[0].reason }}</h6>
            <div class="small text-theme-muted mb-1 text-truncate" :title="upcoming[0].location">
              <i class="bi bi-hospital me-1"></i>{{ upcoming[0].location }}
            </div>
            <div class="small text-theme-main mb-2 text-truncate" :title="upcoming[0].doctor">
              <i class="bi bi-person-badge me-1"></i>BS. {{ upcoming[0].doctor }}
            </div>
            <div class="extra-small text-theme-muted fw-semibold d-flex align-items-center gap-2 flex-wrap">
              <span><i class="bi bi-calendar3 me-1"></i>{{ upcoming[0].weekday }}, {{ formatDate(upcoming[0].rawDate) }}</span>
              <span class="badge bg-primary-subtle text-primary border border-primary-subtle">
                <i class="bi bi-clock me-1"></i>{{ upcoming[0].timeStr }}
              </span>
            </div>
          </div>
        </div>

        <div class="bg-theme-card p-4 rounded-4 shadow-sm border border-theme mb-4">
          <div class="d-flex justify-content-between align-items-center mb-3">
            <h6 class="fw-bold text-theme-main mb-0 d-flex align-items-center">
              <i class="bi bi-calendar3 text-primary me-2"></i>Lịch theo tháng
            </h6>
            <button class="btn btn-sm btn-outline-primary rounded-pill px-2.5 py-0.5 extra-small fw-bold" @click="goToToday">
              Hôm nay
            </button>
          </div>

          <div class="d-flex justify-content-between align-items-center mb-2 px-1">
            <button class="btn btn-sm btn-light bg-theme-light border-theme rounded-circle p-1" style="width: 28px; height: 28px;" @click="prevMonth">
              <i class="bi bi-chevron-left extra-small text-theme-main"></i>
            </button>
            <span class="fw-bold small text-theme-main">{{ monthYearDisplay }}</span>
            <button class="btn btn-sm btn-light bg-theme-light border-theme rounded-circle p-1" style="width: 28px; height: 28px;" @click="nextMonth">
              <i class="bi bi-chevron-right extra-small text-theme-main"></i>
            </button>
          </div>

          <div class="cal-grid cal-weekdays text-theme-muted extra-small fw-bold text-center mb-1">
            <div>T2</div><div>T3</div><div>T4</div><div>T5</div><div>T6</div><div>T7</div><div class="text-danger">CN</div>
          </div>

          <div class="cal-grid cal-days">
            <div
              v-for="(day, idx) in calendarDays"
              :key="idx"
              class="cal-day-cell text-center position-relative"
              :class="{
                'is-other-month': !day.isCurrentMonth,
                'is-today': day.isToday,
                'is-selected': day.isSelected
              }"
              @click="selectDate(day.date)"
            >
              <span>{{ day.dayNumber }}</span>
              <span v-if="day.hasEvent" class="cal-dot bg-primary"></span>
            </div>
          </div>

          <div class="d-flex align-items-center gap-2 mt-3 pt-2 border-top border-theme extra-small text-theme-muted justify-content-center">
            <span class="d-inline-flex align-items-center gap-1">
              <span class="d-inline-block rounded-circle bg-primary" style="width: 7px; height: 7px;"></span> Có lịch hẹn
            </span>
            <span class="mx-1">•</span>
            <span class="d-inline-flex align-items-center gap-1">
              <span class="d-inline-block rounded-circle border border-primary" style="width: 7px; height: 7px;"></span> Hôm nay
            </span>
          </div>
        </div>
      </div>
    </div>

    <div v-if="showModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showModal = false">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 overflow-hidden border border-theme" style="max-width: 550px;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light">
          <h5 class="mb-0 fw-bold text-theme-main">{{ editingId ? 'Cập nhật lịch hẹn' : 'Đặt lịch hẹn mới' }}</h5>
          <button class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showModal = false"></button>
        </div>
        <form @submit.prevent="submitForm" class="p-4 bg-theme-card">
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Lý do khám / Nội dung</label>
            <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="form.reason" placeholder="VD: Khám tổng quát, Đau đầu..." required>
          </div>
          <div class="row mb-3">
            <div class="col-md-6 mb-3 mb-md-0">
              <label class="form-label small fw-bold text-theme-main">Ngày & giờ khám</label>
              <SmartDateInput class="form-control bg-theme-light text-theme-main border-theme" v-model="form.appointmentDate" mode="datetime" required />
            </div>
            <div class="col-md-6">
              <label class="form-label small fw-bold text-theme-main">Bác sĩ phụ trách</label>
              <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="form.doctorName" placeholder="VD: BS. Nguyễn Văn A">
            </div>
          </div>
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Địa điểm / Cơ sở y tế</label>
            <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="form.location" placeholder="VD: Bệnh viện Đa khoa Trung ương..." required>
          </div>
          <div class="mb-3" v-if="editingId">
            <label class="form-label small fw-bold text-theme-main">Kết luận / Chẩn đoán (Nếu có)</label>
            <textarea class="form-control bg-theme-light text-theme-main border-theme" v-model="form.diagnosis" rows="2" placeholder="Nhập kết luận của bác sĩ sau khi khám xong..."></textarea>
          </div>
          <div class="d-grid mt-4">
            <button type="submit" class="btn btn-primary rounded-pill py-2 fw-bold" :disabled="submitting">
              <span v-if="submitting" class="spinner-border spinner-border-sm me-2"></span>
              {{ editingId ? 'Cập nhật ngay' : 'Lưu lịch hẹn' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue';
import axios from 'axios';
import { toast } from '@/utils/toast';
import SmartDateInput from '@/components/common/SmartDateInput.vue';

const upcoming = ref([]);
const past = ref([]);
const profiles = ref([]);
const selectedProfileId = ref(null);
const canEdit = ref(false);
const loading = ref(true);
const showModal = ref(false);
const submitting = ref(false);
const editingId = ref(null);

const searchQuery = ref('');
const calendarDate = ref(new Date());
const selectedCalendarDate = ref(new Date());
const allAppointments = ref([]);

const isDarkMode = computed(() => document.documentElement.getAttribute('data-bs-theme') === 'dark');

const form = reactive({
  reason: '',
  appointmentDate: '',
  doctorName: '',
  location: '',
  diagnosis: ''
});

const toDateKey = (val) => {
  if (!val) return '';
  const d = new Date(val);
  if (Number.isNaN(d.getTime())) return '';
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
};

const pad = (n) => String(n).padStart(2, '0');

const toDatetimeLocal = (val) => {
  if (!val) return '';
  const d = new Date(val);
  if (Number.isNaN(d.getTime())) return '';
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

const formatTime = (dateStr) => {
  if (!dateStr) return '--:--';
  const d = new Date(dateStr);
  if (Number.isNaN(d.getTime())) return '--:--';
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

const getDaysDifference = (targetDate) => {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const target = new Date(targetDate);
  target.setHours(0, 0, 0, 0);
  const diffTime = target.getTime() - today.getTime();
  return Math.round(diffTime / (1000 * 60 * 60 * 24));
};

const getDaysBadge = (targetDate) => {
  const diff = getDaysDifference(targetDate);
  if (diff === 0) return { badgeText: 'Hôm nay', badgeClass: 'bg-danger' };
  if (diff === 1) return { badgeText: 'Ngày mai', badgeClass: 'bg-warning text-dark' };
  if (diff > 1) return { badgeText: `Còn ${diff} ngày`, badgeClass: 'bg-info text-dark' };
  return { badgeText: 'Đã qua', badgeClass: 'bg-secondary' };
};

const getWeekdayName = (dateStr) => {
  if (!dateStr) return '';
  const d = new Date(dateStr);
  const weekdays = ['Chủ Nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy'];
  return weekdays[d.getDay()] || '';
};

const monthYearDisplay = computed(() => {
  const m = calendarDate.value.getMonth() + 1;
  const y = calendarDate.value.getFullYear();
  return `Tháng ${m}, ${y}`;
});

const prevMonth = () => {
  calendarDate.value = new Date(calendarDate.value.getFullYear(), calendarDate.value.getMonth() - 1, 1);
};

const nextMonth = () => {
  calendarDate.value = new Date(calendarDate.value.getFullYear(), calendarDate.value.getMonth() + 1, 1);
};

const goToToday = () => {
  const today = new Date();
  calendarDate.value = new Date(today.getFullYear(), today.getMonth(), 1);
  selectedCalendarDate.value = today;
};

const selectDate = (date) => {
  selectedCalendarDate.value = date;
};

const appointmentDateKeys = computed(() => {
  const set = new Set();
  allAppointments.value.forEach(a => {
    const key = toDateKey(a.appointmentDate);
    if (key) set.add(key);
  });
  return set;
});

function isSameDay(d1, d2) {
  if (!d1 || !d2) return false;
  return (
    d1.getFullYear() === d2.getFullYear() &&
    d1.getMonth() === d2.getMonth() &&
    d1.getDate() === d2.getDate()
  );
}

const calendarDays = computed(() => {
  const year = calendarDate.value.getFullYear();
  const month = calendarDate.value.getMonth();
  const today = new Date();

  const firstDay = new Date(year, month, 1);
  const startDayOfWeek = (firstDay.getDay() + 6) % 7;

  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const prevMonthDays = new Date(year, month, 0).getDate();

  const days = [];

  for (let i = startDayOfWeek - 1; i >= 0; i--) {
    const d = new Date(year, month - 1, prevMonthDays - i);
    days.push({
      date: d,
      dayNumber: d.getDate(),
      isCurrentMonth: false,
      isToday: isSameDay(d, today),
      isSelected: isSameDay(d, selectedCalendarDate.value),
      hasEvent: appointmentDateKeys.value.has(toDateKey(d))
    });
  }

  for (let i = 1; i <= daysInMonth; i++) {
    const d = new Date(year, month, i);
    days.push({
      date: d,
      dayNumber: i,
      isCurrentMonth: true,
      isToday: isSameDay(d, today),
      isSelected: isSameDay(d, selectedCalendarDate.value),
      hasEvent: appointmentDateKeys.value.has(toDateKey(d))
    });
  }

  const remaining = 42 - days.length;
  for (let i = 1; i <= remaining; i++) {
    const d = new Date(year, month + 1, i);
    days.push({
      date: d,
      dayNumber: i,
      isCurrentMonth: false,
      isToday: isSameDay(d, today),
      isSelected: isSameDay(d, selectedCalendarDate.value),
      hasEvent: appointmentDateKeys.value.has(toDateKey(d))
    });
  }

  return days;
});

const filteredPast = computed(() => {
  if (!searchQuery.value.trim()) return past.value;
  const q = searchQuery.value.toLowerCase().trim();
  return past.value.filter(item => 
    (item.reason && item.reason.toLowerCase().includes(q)) ||
    (item.doctor && item.doctor.toLowerCase().includes(q)) ||
    (item.location && item.location.toLowerCase().includes(q)) ||
    (item.diagnosis && item.diagnosis.toLowerCase().includes(q))
  );
});

const fetchAppointments = async () => {
  loading.value = true;
  try {
    const url = selectedProfileId.value ? `/api/appointments?profileId=${selectedProfileId.value}` : '/api/appointments';
    const res = await axios.get(url);
    const data = res.data.appointments || [];
    allAppointments.value = data;
    profiles.value = res.data.profiles || [];
    selectedProfileId.value = res.data.currentProfileId;
    canEdit.value = res.data.canEdit;

    const today = new Date();
    today.setHours(0, 0, 0, 0);
    
    upcoming.value = [];
    past.value = [];

    data.forEach(a => {
      const appDate = new Date(a.appointmentDate);
      appDate.setHours(0, 0, 0, 0);

      const badge = getDaysBadge(a.appointmentDate);
      const weekday = getWeekdayName(a.appointmentDate);
      const parsedDate = new Date(a.appointmentDate);
      const dayNum = parsedDate.getDate();
      const monthNum = parsedDate.getMonth() + 1;
      const yearNum = parsedDate.getFullYear();

      const item = {
        id: a.id,
        day: dayNum,
        monthYear: `T${monthNum}/${yearNum}`,
        weekday: weekday,
        timeStr: formatTime(a.appointmentDate),
        reason: a.reason,
        location: a.location,
        doctor: a.doctorName || 'Chưa rõ',
        rawDate: a.appointmentDate,
        diagnosis: a.diagnosis,
        badgeText: badge.badgeText,
        badgeClass: badge.badgeClass
      };

      if (appDate >= today) {
        upcoming.value.push(item);
      } else {
        past.value.push(item);
      }
    });

    upcoming.value.sort((a, b) => new Date(a.rawDate) - new Date(b.rawDate));
    past.value.sort((a, b) => new Date(b.rawDate) - new Date(a.rawDate));
  } catch (err) {
    console.error("Lỗi tải lịch hẹn:", err);
  } finally {
    loading.value = false;
  }
};

const openCreateModal = () => {
  editingId.value = null;
  form.reason = '';
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  tomorrow.setHours(8, 0, 0, 0);
  form.appointmentDate = toDatetimeLocal(tomorrow);
  form.doctorName = '';
  form.location = '';
  form.diagnosis = '';
  showModal.value = true;
};

const editAppointment = (item) => {
  editingId.value = item.id;
  form.reason = item.reason;
  form.appointmentDate = toDatetimeLocal(item.rawDate);
  form.doctorName = item.doctor === '---' || item.doctor === 'Chưa rõ' ? '' : item.doctor;
  form.location = item.location;
  form.diagnosis = item.diagnosis || '';
  showModal.value = true;
};

const submitForm = async () => {
  submitting.value = true;
  try {
    const payload = {
      ...form,
      id: editingId.value,
      profileId: selectedProfileId.value
    };
    const res = await axios.post('/api/appointments', payload);
    if (res.data.success) {
      toast.success(res.data.message);
      showModal.value = false;
      fetchAppointments();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  } finally {
    submitting.value = false;
  }
};

const deleteAppointment = async (id) => {
  if (!await toast.confirm("Xác nhận xóa", "Bạn có chắc chắn muốn xóa lịch hẹn này?")) return;
  try {
    const res = await axios.delete(`/api/appointments/${id}`);
    if (res.data.success) {
      fetchAppointments();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  }
};

const formatDate = (dateStr) => {
  if (!dateStr) return '---';
  return new Date(dateStr).toLocaleDateString('vi-VN');
};

onMounted(fetchAppointments);
</script>

<style scoped>
.hover-lift { transition: transform 0.2s, box-shadow 0.2s; }
.hover-lift:hover { transform: translateY(-3px); box-shadow: 0 8px 15px rgba(0,0,0,0.05) !important; }
.border-dashed { border: 2px dashed var(--border-color) !important; }
.modal-overlay { position: fixed; top: 0; left: 0; right: 0; bottom: 0; background: rgba(0,0,0,0.6); backdrop-filter: blur(4px); z-index: 2000; }
.nav-pills .nav-link { color: var(--text-muted); font-weight: 500; }
.nav-pills .nav-link.active { background-color: var(--bg-card); color: var(--primary-color); box-shadow: 0 2px 5px rgba(0,0,0,0.1); }
.italic { font-style: italic; }
.border-theme { border-color: var(--border-color) !important; }
.animate-fade-in { animation: fadeIn 0.4s ease-out; }
@keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }

.page-toolbar-actions { width: min(100%, 520px); }
.profile-selector { width: 100%; }
.profile-select { width: 100%; min-width: 0; max-width: 100%; }

.extra-small { font-size: 0.75rem; }

.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}
.cal-day-cell {
  aspect-ratio: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  font-size: 0.82rem;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
  color: var(--text-main);
}
.cal-day-cell:hover {
  background-color: var(--hover-bg);
}
.cal-day-cell.is-other-month {
  opacity: 0.25;
}
.cal-day-cell.is-today {
  border: 1px solid var(--primary-color);
  font-weight: 700;
}
.cal-day-cell.is-selected {
  background-color: var(--primary-color) !important;
  color: #fff !important;
  font-weight: 700;
}
.cal-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  position: absolute;
  bottom: 2px;
}

@media (max-width: 767.98px) {
  .appointments-page {
    padding-left: 0.6rem !important;
    padding-right: 0.6rem !important;
  }

  .page-toolbar {
    flex-direction: column;
    align-items: stretch !important;
    gap: 0.75rem;
    margin-bottom: 1rem !important;
  }

  .page-toolbar h3 {
    font-size: 1.15rem;
    margin-bottom: 0;
  }

  .page-toolbar-actions {
    width: 100%;
  }

  .profile-select,
  .page-toolbar-actions .btn {
    width: 100%;
    min-width: 0;
  }

  .appointments-page .p-4 {
    padding: 0.9rem !important;
  }

  .appointments-page .nav.nav-pills {
    width: 100%;
    display: flex !important;
  }

  .appointments-page .nav.nav-pills .nav-item {
    flex: 1 1 50%;
  }

  .appointments-page .nav.nav-pills .nav-link {
    width: 100%;
    padding-left: 0.6rem !important;
    padding-right: 0.6rem !important;
    font-size: 0.85rem;
  }
}
</style>
