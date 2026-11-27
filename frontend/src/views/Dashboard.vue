<template>
  <div class="container-fluid py-4 px-3 px-md-4 animate-fade-in dashboard-page">
    <div class="row mb-4">
      <div class="col-12">
        <div class="card border-0 rounded-4 shadow-sm overflow-hidden position-relative hover-lift dashboard-hero-card">
          <div class="position-absolute top-0 start-0 w-100 h-100" style="background: linear-gradient(135deg, rgba(13,110,253,0.85) 0%, rgba(0,163,191,0.6) 100%); z-index: 1;"></div>
          <img src="/images/banner2.jpg" alt="Dashboard Banner" class="w-100 h-100 object-fit-cover position-absolute top-0 start-0 z-0">
          <div class="p-4 p-md-5 text-white position-relative z-2">
            <div class="row align-items-center">
              <div class="col-md-8">
                <h1 class="display-5 fw-bold mb-2 dashboard-hero-title">Chào mừng trở lại, {{ userName }}! 👋</h1>
                <p class="lead opacity-75 mb-0 dashboard-hero-subtitle">Hôm nay là một ngày tuyệt vời để theo dõi và cải thiện sức khỏe của bạn.</p>
                <div class="d-md-none mt-3 d-flex gap-2 flex-wrap">
                  <span class="badge bg-white bg-opacity-25 px-3 py-2">Huyết áp: {{ stats.latestMetric?.systolicBP || '--' }}/{{ stats.latestMetric?.diastolicBP || '--' }} mmHg</span>
                </div>
              </div>
              <div class="col-md-4 d-none d-md-block text-end">
                <div class="d-inline-flex gap-3 bg-white bg-opacity-25 p-3 rounded-4 backdrop-blur shadow-sm border border-white border-opacity-25">
                  <div class="text-center px-3">
                    <div class="h4 fw-bold mb-0 text-white">
                      {{ stats.latestMetric?.systolicBP || '--' }}/{{ stats.latestMetric?.diastolicBP || '--' }}
                    </div>
                    <small class="text-white-50 small text-uppercase fw-bold">Huyết áp (mmHg)</small>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="row mb-4" v-if="profiles.length > 1">
      <div class="col-12">
        <div class="bg-theme-card p-3 rounded-3 shadow-sm d-flex align-items-center border border-theme profile-filter-wrap">
          <i class="bi bi-person-badge-fill text-primary me-3 fs-5 flex-shrink-0"></i>
          <span class="fw-bold text-theme-muted me-3 flex-shrink-0 profile-filter-label">Đang xem dữ liệu của:</span>
          <select class="form-select border-0 bg-theme-light fw-bold text-theme-main shadow-none text-truncate"
                  style="max-width: 300px;"
                  v-model="selectedProfile" @change="onProfileChange">
            <option v-for="p in profiles" :key="p.id" :value="p.id" class="bg-theme-card">{{ p.profileName }} ({{ p.fullName }})</option>
          </select>
        </div>
      </div>
    </div>

    <div class="row g-4">
      <div class="col-lg-8">
        <div class="bg-theme-card p-4 rounded-4 shadow-sm mb-4 border border-theme">
          <h5 class="fw-bold mb-4 d-flex align-items-center text-theme-main">
            <i class="bi bi-activity text-primary me-2"></i> Tóm tắt hoạt động
          </h5>
          <div class="row g-2 text-center">
            <div class="col-6 col-md-4 col-xl">
              <router-link to="/appointments" class="text-decoration-none">
                <div class="p-2 bg-primary bg-opacity-10 rounded-4 hover-lift">
                  <h3 class="fw-bold text-primary mb-0">{{ stats.appointmentCount }}</h3>
                  <small class="text-theme-muted text-uppercase fw-bold extra-small">Lịch hẹn</small>
                </div>
              </router-link>
            </div>
            <div class="col-6 col-md-4 col-xl">
              <router-link to="/medications" class="text-decoration-none">
                <div class="p-2 bg-danger bg-opacity-10 rounded-4 hover-lift">
                  <h3 class="fw-bold text-danger mb-0">{{ stats.medicationCount }}</h3>
                  <small class="text-theme-muted text-uppercase fw-bold extra-small">Uống thuốc</small>
                </div>
              </router-link>
            </div>
            <div class="col-6 col-md-4 col-xl">
              <router-link to="/vaccinations" class="text-decoration-none">
                <div class="p-2 bg-success bg-opacity-10 rounded-4 hover-lift">
                  <h3 class="fw-bold text-success mb-0">{{ stats.vaccinationCount }}</h3>
                  <small class="text-theme-muted text-uppercase fw-bold extra-small">Tiêm chủng</small>
                </div>
              </router-link>
            </div>
            <div class="col-6 col-md-4 col-xl">
              <router-link to="/documents" class="text-decoration-none">
                <div class="p-2 bg-info bg-opacity-10 rounded-4 hover-lift">
                  <h3 class="fw-bold text-info mb-0">{{ stats.documentCount }}</h3>
                  <small class="text-theme-muted text-uppercase fw-bold extra-small">Tài liệu</small>
                </div>
              </router-link>
            </div>
            <div class="col-6 col-md-4 col-xl">
              <router-link to="/insurance" class="text-decoration-none">
                <div class="p-2 bg-warning bg-opacity-10 rounded-4 hover-lift">
                  <h3 class="fw-bold text-warning mb-0">{{ stats.insuranceCount }}</h3>
                  <small class="text-theme-muted text-uppercase fw-bold extra-small">BHYT</small>
                </div>
              </router-link>
            </div>
          </div>

          <div class="mt-5">
            <div class="d-flex justify-content-between align-items-center mb-4">
              <h5 class="fw-bold mb-0 text-theme-main"><i class="bi bi-graph-up text-success me-2"></i>Chỉ số BMI</h5>
              <router-link to="/body-metrics" class="btn btn-sm btn-link text-decoration-none p-0 text-primary fw-bold">Xem chi tiết <i class="bi bi-arrow-right"></i></router-link>
            </div>
            <div class="dashboard-chart-wrap">
              <Line v-if="chartData" :data="chartData" :options="chartOptions" />
              <div v-else class="p-5 text-center bg-theme-light rounded-4 border-dashed border-2 border-theme">
                <i class="bi bi-bar-chart display-4 opacity-25 text-theme-muted"></i>
                <p class="mt-2 text-theme-muted">Chưa có đủ dữ liệu để vẽ biểu đồ.</p>
              </div>
            </div>
          </div>
        </div>

        <div class="row g-4 mb-4">
          <div class="col-md-6">
            <div class="bg-theme-card p-4 rounded-4 shadow-sm h-100 text-center border-bottom border-primary border-4 border-start border-end border-top border-theme">
              <i class="bi bi-heart-pulse text-primary display-5 mb-2 d-block"></i>
              <h6 class="text-theme-muted text-uppercase fw-bold mb-2">Huyết áp trung bình</h6>
              <h3 class="fw-bold text-theme-main">{{ stats.avgSystolic || '--' }}/{{ stats.avgDiastolic || '--' }} <small class="fw-normal text-theme-muted fs-6">mmHg</small></h3>
            </div>
          </div>
          <div class="col-md-6">
            <div class="bg-theme-card p-4 rounded-4 shadow-sm h-100 text-center border-bottom border-success border-4 border-start border-end border-top border-theme">
              <i class="bi bi-speedometer2 text-success display-5 mb-2 d-block"></i>
              <h6 class="text-theme-muted text-uppercase fw-bold mb-2">BMI trung bình</h6>
              <h3 class="fw-bold text-theme-main">{{ stats.avgBmi || '--' }}</h3>
              <span class="badge" :class="getBmiClass(stats.avgBmi)">{{ getBmiLabel(stats.avgBmi) }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="col-lg-4">
        <div class="bg-theme-card p-4 rounded-4 shadow-sm h-100 border border-theme d-flex flex-column">
          <div class="d-flex justify-content-between align-items-center mb-3">
            <h5 class="fw-bold mb-0 text-theme-main d-flex align-items-center">
              <i class="bi bi-calendar3 text-primary me-2"></i> Lịch sức khỏe
            </h5>
            <button class="btn btn-sm btn-outline-primary rounded-pill px-2.5 py-0.5 extra-small fw-bold" @click="goToToday">
              Hôm nay
            </button>
          </div>

          <div class="d-flex justify-content-between align-items-center py-2 px-1 mb-2 bg-theme-light rounded-3">
            <button type="button" class="btn btn-sm btn-link text-theme-main p-1 cal-nav-btn" @click="prevMonth" title="Tháng trước">
              <i class="bi bi-chevron-left fs-6"></i>
            </button>
            <span class="fw-bold text-theme-main small text-capitalize">{{ monthYearDisplay }}</span>
            <button type="button" class="btn btn-sm btn-link text-theme-main p-1 cal-nav-btn" @click="nextMonth" title="Tháng sau">
              <i class="bi bi-chevron-right fs-6"></i>
            </button>
          </div>

          <div class="cal-grid cal-weekdays mb-1 text-center text-theme-muted fw-bold extra-small">
            <div>T2</div>
            <div>T3</div>
            <div>T4</div>
            <div>T5</div>
            <div>T6</div>
            <div>T7</div>
            <div class="text-danger">CN</div>
          </div>

          <div class="cal-grid cal-days mb-3">
            <div
              v-for="(day, idx) in calendarDays"
              :key="idx"
              class="cal-day-cell text-center position-relative"
              :class="{
                'is-other-month': !day.isCurrentMonth,
                'is-today': day.isToday,
                'is-selected': isSameDate(day.date, selectedDate)
              }"
              @click="selectDate(day.date)"
            >
              <span class="cal-day-num">{{ day.dayNumber }}</span>
              <div class="cal-dots-wrap" v-if="day.events && day.events.length > 0">
                <span
                  v-for="(evt, eIdx) in day.events.slice(0, 3)"
                  :key="eIdx"
                  class="cal-dot"
                  :class="getDotClass(evt.type)"
                ></span>
              </div>
            </div>
          </div>

          <div class="d-flex justify-content-center flex-wrap gap-2 py-2 border-top border-bottom border-theme mb-3 extra-small text-theme-muted">
            <span class="d-flex align-items-center gap-1">
              <span class="cal-dot cal-dot-appointment"></span> Khám bệnh
            </span>
            <span class="d-flex align-items-center gap-1">
              <span class="cal-dot cal-dot-vaccination"></span> Tiêm chủng
            </span>
            <span class="d-flex align-items-center gap-1">
              <span class="cal-dot cal-dot-medication"></span> Uống thuốc
            </span>
          </div>

          <div class="flex-grow-1 d-flex flex-column">
            <div class="d-flex justify-content-between align-items-center mb-2">
              <small class="fw-bold text-theme-muted text-uppercase extra-small">
                Ngày: <span class="text-primary">{{ formattedSelectedDate }}</span>
              </small>
              <span class="badge bg-primary bg-opacity-10 text-primary extra-small">
                {{ selectedDateEvents.length }} sự kiện
              </span>
            </div>

            <div v-if="selectedDateEvents.length > 0" class="d-flex flex-column gap-2 overflow-auto" style="max-height: 240px;">
              <div
                v-for="(evt, idx) in selectedDateEvents"
                :key="idx"
                class="p-2.5 rounded-3 bg-theme-light border-start border-4 shadow-sm"
                :class="getEventBorderClass(evt.type)"
              >
                <div class="d-flex justify-content-between align-items-start mb-1">
                  <span class="badge rounded-pill extra-small" :class="getEventBadgeClass(evt.type)">
                    {{ getEventTypeLabel(evt.type) }}
                  </span>
                  <small class="fw-bold text-primary" v-if="evt.time">
                    <i class="bi bi-clock me-1"></i>{{ evt.time }}
                  </small>
                </div>
                <div class="fw-bold small text-theme-main">{{ evt.title }}</div>
                <small class="text-theme-muted d-block" v-if="evt.location">
                  <i class="bi bi-geo-alt me-1"></i>{{ evt.location }}
                </small>
                <small class="text-theme-muted d-block" v-if="evt.doctorName">
                  <i class="bi bi-person-doctor me-1"></i>{{ evt.doctorName }}
                </small>
              </div>
            </div>

            <div v-else class="text-center py-4 text-theme-muted bg-theme-light rounded-3 border-dashed border-theme my-auto">
              <i class="bi bi-calendar2-check display-6 opacity-25 text-primary"></i>
              <p class="extra-small mt-2 mb-0 text-theme-muted">Không có lịch hẹn hay nhắc nhở nào trong ngày này.</p>
              <router-link to="/appointments" class="btn btn-sm btn-link text-primary text-decoration-none extra-small fw-bold mt-1 p-0">
                + Thêm lịch hẹn mới
              </router-link>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue';
import axios from 'axios';
import { Line } from 'vue-chartjs';
import { Chart as ChartJS, Title, Tooltip, Legend, LineElement, PointElement, CategoryScale, LinearScale } from 'chart.js';

ChartJS.register(Title, Tooltip, Legend, LineElement, PointElement, CategoryScale, LinearScale);

const userName = ref('Bạn');
const profiles = ref([]);
const selectedProfile = ref(null);
const stats = ref({
  appointmentCount: 0,
  medicationCount: 0,
  vaccinationCount: 0,
  documentCount: 0,
  insuranceCount: 0,
  latestMetric: null,
  avgBmi: 0,
  avgSystolic: 0,
  avgDiastolic: 0,
  chartLabels: [],
  chartBmis: [],
  chartWeights: [],
  todayAppointments: []
});

const calendarDate = ref(new Date());
const selectedDate = ref(new Date());
const scheduleEvents = ref([]);

function toDateKey(val) {
  if (!val) return '';
  if (typeof val === 'string') return val.substring(0, 10);
  if (val instanceof Date) {
    const y = val.getFullYear();
    const m = String(val.getMonth() + 1).padStart(2, '0');
    const d = String(val.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
  }
  return '';
}

function isSameDate(d1, d2) {
  if (!d1 || !d2) return false;
  return (
    d1.getFullYear() === d2.getFullYear() &&
    d1.getMonth() === d2.getMonth() &&
    d1.getDate() === d2.getDate()
  );
}

const monthYearDisplay = computed(() => {
  const m = calendarDate.value.getMonth() + 1;
  const y = calendarDate.value.getFullYear();
  return `Tháng ${m}, ${y}`;
});

const formattedSelectedDate = computed(() => {
  const d = selectedDate.value;
  const day = String(d.getDate()).padStart(2, '0');
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const year = d.getFullYear();
  return `${day}/${month}/${year}`;
});

const prevMonth = () => {
  calendarDate.value = new Date(
    calendarDate.value.getFullYear(),
    calendarDate.value.getMonth() - 1,
    1
  );
};

const nextMonth = () => {
  calendarDate.value = new Date(
    calendarDate.value.getFullYear(),
    calendarDate.value.getMonth() + 1,
    1
  );
};

const goToToday = () => {
  const today = new Date();
  calendarDate.value = new Date(today.getFullYear(), today.getMonth(), 1);
  selectedDate.value = today;
};

const selectDate = (date) => {
  selectedDate.value = date;
};

const calendarDays = computed(() => {
  const year = calendarDate.value.getFullYear();
  const month = calendarDate.value.getMonth();
  const today = new Date();

  const firstDay = new Date(year, month, 1);
  const startDayOfWeek = (firstDay.getDay() + 6) % 7;

  const daysInCurrentMonth = new Date(year, month + 1, 0).getDate();
  const daysInPrevMonth = new Date(year, month, 0).getDate();

  const days = [];

  for (let i = startDayOfWeek - 1; i >= 0; i--) {
    const d = new Date(year, month - 1, daysInPrevMonth - i);
    days.push({
      date: d,
      dayNumber: d.getDate(),
      isCurrentMonth: false,
      isToday: isSameDate(d, today),
      events: getEventsForDate(d)
    });
  }

  for (let i = 1; i <= daysInCurrentMonth; i++) {
    const d = new Date(year, month, i);
    days.push({
      date: d,
      dayNumber: i,
      isCurrentMonth: true,
      isToday: isSameDate(d, today),
      events: getEventsForDate(d)
    });
  }

  const remainingCells = (7 - (days.length % 7)) % 7;
  for (let i = 1; i <= remainingCells; i++) {
    const d = new Date(year, month + 1, i);
    days.push({
      date: d,
      dayNumber: i,
      isCurrentMonth: false,
      isToday: isSameDate(d, today),
      events: getEventsForDate(d)
    });
  }

  return days;
});

function getEventsForDate(date) {
  const key = toDateKey(date);
  return scheduleEvents.value.filter(e => e.dateStr === key);
}

const selectedDateEvents = computed(() => {
  const key = toDateKey(selectedDate.value);
  return scheduleEvents.value.filter(e => e.dateStr === key);
});

const getDotClass = (type) => {
  if (type === 'appointment') return 'cal-dot-appointment';
  if (type === 'vaccination') return 'cal-dot-vaccination';
  return 'cal-dot-medication';
};

const getEventBorderClass = (type) => {
  if (type === 'appointment') return 'border-primary';
  if (type === 'vaccination') return 'border-success';
  return 'border-danger';
};

const getEventBadgeClass = (type) => {
  if (type === 'appointment') return 'bg-primary bg-opacity-10 text-primary';
  if (type === 'vaccination') return 'bg-success bg-opacity-10 text-success';
  return 'bg-danger bg-opacity-10 text-danger';
};

const getEventTypeLabel = (type) => {
  if (type === 'appointment') return 'Lịch khám';
  if (type === 'vaccination') return 'Tiêm chủng';
  return 'Uống thuốc';
};

const getComputedStyleValue = (varName) => {
  return getComputedStyle(document.documentElement).getPropertyValue(varName).trim();
};

const chartData = computed(() => {
  if (!stats.value.chartLabels || stats.value.chartLabels.length === 0) return null;
  const labels = [...stats.value.chartLabels].reverse();
  const bmiData = [...stats.value.chartBmis].reverse();

  return {
    labels: labels,
    datasets: [
      {
        label: 'BMI',
        borderColor: '#198754',
        backgroundColor: '#198754',
        data: bmiData,
        tension: 0.3,
        pointRadius: 4,
        yAxisID: 'y'
      }
    ]
  };
});

const chartOptions = computed(() => {
  const gridColor = getComputedStyleValue('--chart-grid') || 'rgba(0,0,0,0.05)';
  const textColor = getComputedStyleValue('--chart-text') || '#94a3b8';

  return {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { position: 'top', labels: { usePointStyle: true, font: { weight: 'bold' }, color: textColor } }
    },
    scales: {
      y: {
        type: 'linear',
        display: true,
        position: 'left',
        grid: { color: gridColor },
        ticks: { color: textColor }
      },
      x: {
        grid: { display: false },
        ticks: { color: textColor }
      }
    }
  };
});

const fetchScheduleEvents = async (profileId) => {
  const events = [];
  try {
    const appUrl = profileId ? `/api/appointments?profileId=${profileId}` : '/api/appointments';
    const appRes = await axios.get(appUrl);
    const appList = appRes.data?.appointments || [];
    appList.forEach(a => {
      events.push({
        id: `app-${a.id}`,
        dateStr: toDateKey(a.appointmentDate),
        type: 'appointment',
        time: a.appointmentDate ? new Date(a.appointmentDate).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: false }) : '',
        title: a.reason || 'Lịch hẹn khám bệnh',
        location: a.location,
        doctorName: a.doctorName
      });
    });
  } catch (err) {
    console.error("Lỗi tải lịch hẹn:", err);
  }

  try {
    const vacUrl = profileId ? `/api/vaccinations?profileId=${profileId}` : '/api/vaccinations';
    const vacRes = await axios.get(vacUrl);
    const vacList = vacRes.data?.vaccinations || [];
    vacList.forEach(v => {
      if (v.vaccinationDate) {
        const isScheduled = v.status === 'SCHEDULED';
        events.push({
          id: `vac-${v.id}`,
          dateStr: toDateKey(v.vaccinationDate),
          type: 'vaccination',
          time: '',
          title: `${isScheduled ? 'Hẹn tiêm' : 'Đã tiêm'}: ${v.vaccineName || ''} (Mũi ${v.doseNumber || 1})`,
          location: v.location,
          doctorName: null
        });
      }
      // Bỏ ngày hẹn ở mũi cũ nếu mũi kế tiếp đã được tạo (đã hẹn hoặc đã tiêm) để không hiện trùng
      const superseded = vacList.some(o =>
        (o.vaccineName || '').trim().toLowerCase() === (v.vaccineName || '').trim().toLowerCase() &&
        (o.doseNumber || 1) > (v.doseNumber || 1)
      );
      if (v.nextDoseDate && v.status !== 'SCHEDULED' && !superseded) {
        const nextDoseNum = v.doseNumber ? v.doseNumber + 1 : 2;
        events.push({
          id: `vac-next-${v.id}`,
          dateStr: toDateKey(v.nextDoseDate),
          type: 'vaccination',
          time: '',
          title: `Hẹn tiêm: ${v.vaccineName || ''} (Mũi ${nextDoseNum})`,
          location: v.location,
          doctorName: null
        });
      }
    });
  } catch (err) {
    console.error("Lỗi tải lịch tiêm chủng:", err);
  }

  scheduleEvents.value = events;
};

const fetchDashboardData = async (profileId = null) => {
  try {
    const url = profileId ? `/api/dashboard/stats?profileId=${profileId}` : '/api/dashboard/stats';
    const res = await axios.get(url);
    stats.value = res.data;
    selectedProfile.value = res.data.currentProfileId;

    await fetchScheduleEvents(res.data.currentProfileId);

    if (res.data.todayAppointments && res.data.todayAppointments.length > 0) {
      const todayKey = toDateKey(new Date());
      res.data.todayAppointments.forEach(app => {
        if (!scheduleEvents.value.some(e => e.id === `app-${app.id}`)) {
          scheduleEvents.value.push({
            id: `app-${app.id}`,
            dateStr: todayKey,
            type: 'appointment',
            time: app.time,
            title: app.reason,
            location: app.location,
            doctorName: app.doctorName
          });
        }
      });
    }
  } catch (err) {
    console.error("Lỗi lấy dữ liệu dashboard:", err);
  }
};

const fetchProfiles = async () => {
  try {
    const res = await axios.get('/api/user-profile/list');
    profiles.value = res.data.myProfiles || [];
  } catch (err) {
    console.error("Lỗi lấy danh sách hồ sơ:", err);
  }
};

const fetchUser = async () => {
  try {
    const res = await axios.get('/api/auth/me');
    userName.value = res.data.fullName;
  } catch (err) {
    console.error("Lỗi lấy thông tin user:", err);
  }
};

const onProfileChange = () => {
  fetchDashboardData(selectedProfile.value);
};

const getBmiClass = (bmi) => {
  if (!bmi) return 'bg-secondary';
  if (bmi < 18.5) return 'bg-info';
  if (bmi < 25) return 'bg-success';
  if (bmi < 30) return 'bg-warning text-dark';
  return 'bg-danger';
};

const getBmiLabel = (bmi) => {
  if (!bmi) return 'Chưa có dữ liệu';
  if (bmi < 18.5) return 'Gầy';
  if (bmi < 25) return 'Bình thường';
  if (bmi < 30) return 'Tiền béo phì';
  return 'Béo phì';
};

onMounted(() => {
  fetchUser();
  fetchProfiles();
  fetchDashboardData();
});
</script>

<style scoped>
.hover-lift { transition: transform 0.25s ease, box-shadow 0.25s ease; cursor: pointer; }
.hover-lift:hover { transform: translateY(-5px); box-shadow: 0 10px 20px rgba(0,0,0,0.1) !important; }
.backdrop-blur { backdrop-filter: blur(8px); -webkit-backdrop-filter: blur(8px); }
.extra-small { font-size: 0.72rem; }
.border-dashed { border-style: dashed !important; }
.animate-fade-in { animation: fadeIn 0.6s ease-out; }
@keyframes fadeIn { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: translateY(0); } }
.dashboard-chart-wrap { height: 280px; position: relative; }

.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 3px;
}

.cal-day-cell {
  aspect-ratio: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.15s ease;
  user-select: none;
  font-size: 0.82rem;
  font-weight: 500;
  color: var(--text-main);
  padding: 2px;
}

.cal-day-cell:hover {
  background-color: var(--hover-bg);
}

.cal-day-cell.is-other-month {
  opacity: 0.25;
}

.cal-day-cell.is-today {
  border: 1.5px solid var(--primary-color);
  font-weight: 700;
}

.cal-day-cell.is-selected {
  background-color: var(--primary-color) !important;
  color: #ffffff !important;
  font-weight: 700;
}

.cal-dots-wrap {
  display: flex;
  gap: 2px;
  margin-top: 1px;
  height: 4px;
}

.cal-dot {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  display: inline-block;
}

.cal-dot-appointment {
  background-color: #0d6efd;
}

.cal-dot-vaccination {
  background-color: #198754;
}

.cal-dot-medication {
  background-color: #dc3545;
}

.cal-day-cell.is-selected .cal-dot {
  background-color: #ffffff !important;
}

.cal-nav-btn {
  text-decoration: none;
}

.cal-nav-btn:hover {
  color: var(--primary-color) !important;
}

@media (max-width: 991.98px) {
  .profile-filter-wrap {
    flex-direction: column;
    align-items: stretch !important;
    gap: 0.5rem;
  }

  .profile-filter-label {
    margin-right: 0 !important;
  }

  .profile-filter-wrap .form-select {
    max-width: 100% !important;
  }
}

@media (max-width: 767.98px) {
  .dashboard-page {
    padding-top: 0.75rem !important;
    padding-left: 0.6rem !important;
    padding-right: 0.6rem !important;
  }

  .dashboard-hero-card .p-4 {
    padding: 1rem !important;
  }

  .dashboard-hero-title {
    font-size: 1.35rem !important;
    line-height: 1.25;
  }

  .dashboard-hero-subtitle {
    font-size: 0.92rem;
  }

  .dashboard-page .bg-theme-card.p-4 {
    padding: 0.9rem !important;
  }

  .dashboard-page .row.g-4 {
    --bs-gutter-x: 0.75rem;
    --bs-gutter-y: 0.75rem;
  }

  .dashboard-page .h3 {
    font-size: 1.2rem;
  }

  .dashboard-chart-wrap {
    height: 220px;
  }
}
</style>
