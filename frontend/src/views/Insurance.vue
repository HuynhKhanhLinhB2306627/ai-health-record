<template>
  <div class="container-fluid py-3 animate-fade-in insurance-page">
    <!-- Page Header & Toolbar -->
    <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3 mb-4 page-toolbar">
      <div>
        <h4 class="fw-bold mb-1 text-theme-main d-flex align-items-center gap-2">
          <i class="bi bi-shield-check text-primary"></i>
          Thẻ bảo hiểm y tế
        </h4>
        <p class="small text-theme-muted mb-0">Quản lý thẻ BHYT điện tử phục vụ khám chữa bệnh và thanh toán viện phí</p>
      </div>

      <div class="d-flex align-items-center gap-2 page-toolbar-actions">
        <!-- Profile Selector -->
        <div class="profile-selector shadow-sm rounded-pill bg-theme-card ps-3 pe-2 py-1 border border-theme d-flex align-items-center flex-grow-1">
          <i class="bi bi-person-circle text-primary me-2 flex-shrink-0"></i>
          <select class="form-select border-0 bg-transparent fw-semibold text-theme-main profile-select py-0" 
                  v-model="selectedProfileId" @change="fetchCards" style="box-shadow: none;">
            <option v-for="p in profiles" :key="p.id" :value="p.id" class="bg-theme-card text-theme-main">
              {{ p.fullName }} ({{ p.profileName }})
            </option>
          </select>
        </div>

        <!-- Add Button -->
        <button v-if="canEdit" class="btn btn-primary shadow-sm rounded-pill px-3 fw-bold flex-shrink-0 d-flex align-items-center gap-1" 
                @click="openCreateModal">
          <i class="bi bi-plus-lg"></i>
          <span class="d-none d-sm-inline">Thêm thẻ mới</span>
        </button>
      </div>
    </div>

    <!-- Loading State -->
    <div v-if="loading" class="text-center py-5">
      <div class="spinner-border text-primary" role="status"></div>
      <p class="small text-theme-muted mt-2">Đang tải thẻ BHYT...</p>
    </div>

    <!-- Empty State -->
    <div v-else-if="cards.length === 0" class="text-center py-5 bg-theme-card rounded-4 shadow-sm border border-dashed border-theme my-3">
      <div class="empty-icon-wrap mx-auto mb-3">
        <i class="bi bi-credit-card-2-front fs-1 text-theme-muted opacity-50"></i>
      </div>
      <h6 class="fw-bold text-theme-main mb-1">Chưa có thông tin thẻ BHYT</h6>
      <p class="text-theme-muted small mb-3">Thêm thẻ BHYT để thuận tiện tra cứu quyền lợi và thông tin khám chữa bệnh.</p>
      <button v-if="canEdit" class="btn btn-primary btn-sm rounded-pill px-4 fw-medium" @click="openCreateModal">
        <i class="bi bi-plus-circle me-1"></i> Thêm thẻ ngay
      </button>
    </div>

    <!-- Cards Grid -->
    <div v-else class="row row-cols-1 row-cols-md-2 row-cols-xl-3 g-4">
      <div class="col" v-for="card in cards" :key="card.id">
        <div class="card bg-theme-card h-100 shadow-sm border border-theme rounded-4 overflow-hidden hover-lift bhyt-card"
             :class="{ 'card-expired': getCardStatus(card.expiryDate).status === 'expired', 'card-warning': getCardStatus(card.expiryDate).status === 'warning' }">
          
          <!-- Top Accent Stripe -->
          <div class="card-accent-stripe" :class="getCardStatus(card.expiryDate).stripeClass"></div>

          <div class="card-body p-4 d-flex flex-column justify-content-between">
            <!-- Header: Emblem + Title + Status Badge + Menu -->
            <div>
              <div class="d-flex justify-content-between align-items-start mb-3">
                <div class="d-flex align-items-center gap-2.5">
                  <div class="card-emblem-box rounded-3 d-flex align-items-center justify-content-center"
                       :class="getCardStatus(card.expiryDate).emblemClass">
                    <i class="bi bi-shield-fill-plus fs-5"></i>
                  </div>
                  <div>
                    <h6 class="mb-0 fw-bold text-theme-main text-uppercase tracking-wide" style="font-size: 0.88rem;">BẢO HIỂM Y TẾ</h6>
                    <small class="text-theme-muted extra-small">BẢO HIỂM XÃ HỘI VIỆT NAM</small>
                  </div>
                </div>

                <div class="d-flex align-items-center gap-2">
                  <span class="badge rounded-pill px-2.5 py-1 extra-small fw-semibold border" 
                        :class="getCardStatus(card.expiryDate).badgeClass">
                    <i class="bi me-1" :class="getCardStatus(card.expiryDate).icon"></i>
                    {{ getCardStatus(card.expiryDate).text }}
                  </span>

                  <!-- Options Menu -->
                  <div v-if="canEdit" class="dropdown">
                    <button class="btn btn-light bg-theme-light text-theme-main border border-theme btn-sm rounded-circle shadow-none p-0 d-flex align-items-center justify-content-center" 
                            style="width: 28px; height: 28px;"
                            data-bs-toggle="dropdown" title="Tùy chọn">
                      <i class="bi bi-three-dots-vertical"></i>
                    </button>
                    <ul class="dropdown-menu dropdown-menu-end shadow-lg border border-theme p-2 bg-theme-card">
                      <li>
                        <button class="dropdown-item rounded-2 text-theme-main small py-1" @click="editCard(card)">
                          <i class="bi bi-pencil me-2 text-primary"></i>Chỉnh sửa
                        </button>
                      </li>
                      <li>
                        <button class="dropdown-item text-danger rounded-2 small py-1" @click="deleteCard(card.id)">
                          <i class="bi bi-trash3 me-2"></i>Xóa thẻ
                        </button>
                      </li>
                    </ul>
                  </div>
                </div>
              </div>

              <!-- Card Number Box -->
              <div class="card-number-panel rounded-3 p-2.5 px-3 mb-3 bg-theme-light border border-theme d-flex justify-content-between align-items-center">
                <div>
                  <div class="extra-small text-theme-muted text-uppercase fw-bold">Mã số thẻ BHYT</div>
                  <div class="card-number-display fw-bold text-primary font-monospace">{{ formatCardNumber(card.cardNumber) }}</div>
                </div>
                <button class="btn btn-sm btn-outline-primary rounded-pill px-2.5 py-1 copy-btn" 
                        @click="copyCardNumber(card.cardNumber)" 
                        title="Sao chép số thẻ">
                  <i class="bi bi-copy me-1"></i>
                  <span>Sao chép</span>
                </button>
              </div>

              <!-- Cardholder Info Grid -->
              <div class="row g-2 mb-3">
                <div class="col-7">
                  <div class="extra-small text-theme-muted text-uppercase fw-bold mb-0.5">Họ và tên</div>
                  <div class="small fw-bold text-theme-main text-uppercase text-truncate" :title="card.fullName || currentProfileName">
                    {{ card.fullName || currentProfileName || '---' }}
                  </div>
                </div>
                <div class="col-5">
                  <div class="extra-small text-theme-muted text-uppercase fw-bold mb-0.5">Ngày sinh / Phái</div>
                  <div class="small fw-semibold text-theme-main text-truncate">
                    {{ formatDate(card.dateOfBirth || currentProfileDob) }}
                    <span v-if="card.gender || currentProfileGender" class="text-theme-muted font-normal"> ({{ card.gender || currentProfileGender }})</span>
                  </div>
                </div>
              </div>

              <!-- Registration Place -->
              <div class="mb-3">
                <div class="extra-small text-theme-muted text-uppercase fw-bold mb-0.5">Nơi ĐKKCB ban đầu</div>
                <div class="small text-theme-main d-flex align-items-center gap-1.5 text-truncate" :title="card.registrationPlace">
                  <i class="bi bi-hospital text-primary flex-shrink-0"></i>
                  <span class="text-truncate fw-medium">{{ card.registrationPlace }}</span>
                </div>
              </div>
            </div>

            <!-- Footer: Validity & Mini QR -->
            <div class="pt-3 border-top border-theme d-flex justify-content-between align-items-end">
              <div>
                <div class="extra-small text-theme-muted text-uppercase fw-bold mb-0.5">Thời hạn thẻ</div>
                <div class="small text-theme-main">
                  <span>{{ formatDate(card.issueDate) }}</span>
                  <span class="text-theme-muted mx-1">→</span>
                  <strong :class="getCardStatus(card.expiryDate).dateClass">{{ formatDate(card.expiryDate) }}</strong>
                </div>
                <div v-if="getCardStatus(card.expiryDate).alertText" class="extra-small mt-1 fw-medium" 
                     :class="getCardStatus(card.expiryDate).alertClass">
                  <i class="bi bi-info-circle me-1"></i>{{ getCardStatus(card.expiryDate).alertText }}
                </div>
              </div>

              <!-- Mini QR Simulation -->
              <div class="mini-qr-box bg-white p-1 rounded-2 border border-theme shadow-xs flex-shrink-0 ms-2" title="Mã số BHYT điện tử">
                <svg viewBox="0 0 24 24" width="36" height="36" fill="currentColor">
                  <path d="M2 2h8v8H2V2zm2 2v4h4V4H4zm10-2h8v8h-8V2zm2 2v4h4V4h-4zM2 14h8v8H2v-8zm2 2v4h4v-4H4zm14-2h4v2h-4v-2zm-4 0h2v4h-2v-4zm2 4h4v4h-2v-2h-2v-2zm2-2h2v2h-2v-2zm-4 2h2v2h-2v-2zm0-6h2v2h-2v-2zm-2 2h2v2h-2v-2z" fill="#0d6efd" />
                </svg>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Modal Create / Edit -->
    <div v-if="showModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showModal = false">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 overflow-hidden border border-theme" style="max-width: 520px;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light">
          <h5 class="mb-0 fw-bold text-theme-main d-flex align-items-center gap-2">
            <i class="bi bi-shield-plus text-primary"></i>
            {{ editingId ? 'Cập nhật thẻ BHYT' : 'Thêm thẻ BHYT mới' }}
          </h5>
          <button class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showModal = false"></button>
        </div>
        
        <form @submit.prevent="submitForm" class="p-4 bg-theme-card">
          <!-- Card Number -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Số thẻ BHYT <span class="text-danger">*</span></label>
            <input type="text" class="form-control bg-theme-light text-theme-main border-theme rounded-3 text-uppercase font-monospace fw-semibold" 
                   v-model="form.cardNumber" @input="form.cardNumber = form.cardNumber.toUpperCase()" 
                   placeholder="VD: GD4797921200021" required>
            <div class="form-text extra-small text-theme-muted">Mã thẻ chuẩn 10 hoặc 15 ký tự in hoa.</div>
          </div>

          <!-- Registration Place -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Nơi đăng ký KCB ban đầu <span class="text-danger">*</span></label>
            <input type="text" class="form-control bg-theme-light text-theme-main border-theme rounded-3" 
                   v-model="form.registrationPlace" placeholder="VD: Bệnh viện Đa khoa Trung ương" required>
          </div>

          <!-- Date Fields -->
          <div class="row g-3 mb-4">
            <div class="col-12 col-md-6">
              <label class="form-label small fw-bold text-theme-main">Ngày cấp <span class="text-danger">*</span></label>
              <SmartDateInput class="form-control bg-theme-light text-theme-main border-theme rounded-3" 
                              v-model="form.issueDate" required />
            </div>
            <div class="col-12 col-md-6">
              <label class="form-label small fw-bold text-theme-main">Ngày hết hạn <span class="text-danger">*</span></label>
              <SmartDateInput class="form-control bg-theme-light text-theme-main border-theme rounded-3" 
                              v-model="form.expiryDate" required />
            </div>
          </div>

          <!-- Submit -->
          <div class="d-flex justify-content-end gap-2 pt-2 border-top border-theme">
            <button type="button" class="btn btn-light bg-theme-light text-theme-muted border-theme rounded-pill px-4" 
                    @click="showModal = false">
              Hủy
            </button>
            <button type="submit" class="btn btn-primary rounded-pill px-4 fw-bold" :disabled="submitting">
              <span v-if="submitting" class="spinner-border spinner-border-sm me-2"></span>
              {{ editingId ? 'Cập nhật' : 'Lưu thẻ BHYT' }}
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

const cards = ref([]);
const profiles = ref([]);
const selectedProfileId = ref(null);
const canEdit = ref(false);
const loading = ref(true);
const showModal = ref(false);
const submitting = ref(false);
const editingId = ref(null);

const isDarkMode = computed(() => document.documentElement.getAttribute('data-bs-theme') === 'dark');

const currentProfile = computed(() => {
  return profiles.value.find(p => p.id === selectedProfileId.value);
});

const currentProfileName = computed(() => currentProfile.value?.fullName || '');
const currentProfileDob = computed(() => currentProfile.value?.dateOfBirth || '');
const currentProfileGender = computed(() => currentProfile.value?.gender || '');

const form = reactive({
  cardNumber: '',
  registrationPlace: '',
  issueDate: '',
  expiryDate: ''
});

const fetchCards = async () => {
  loading.value = true;
  try {
    const url = selectedProfileId.value ? `/api/insurance?profileId=${selectedProfileId.value}` : '/api/insurance';
    const res = await axios.get(url);
    cards.value = res.data.cards || [];
    profiles.value = res.data.profiles || [];
    selectedProfileId.value = res.data.currentProfileId;
    canEdit.value = res.data.canEdit;
  } catch (err) {
    console.error("Lỗi tải thông tin thẻ BHYT", err);
    toast.error("Không thể tải dữ liệu thẻ BHYT. Vui lòng kiểm tra lại kết nối.");
  } finally {
    loading.value = false;
  }
};

const openCreateModal = () => {
  editingId.value = null;
  form.cardNumber = '';
  form.registrationPlace = '';
  form.issueDate = '';
  form.expiryDate = '';
  showModal.value = true;
};

const editCard = (card) => {
  editingId.value = card.id;
  form.cardNumber = card.cardNumber || '';
  form.registrationPlace = card.registrationPlace || '';
  form.issueDate = card.issueDate || '';
  form.expiryDate = card.expiryDate || '';
  showModal.value = true;
};

const submitForm = async () => {
  if (form.issueDate && form.expiryDate) {
    const issue = new Date(form.issueDate);
    const exp = new Date(form.expiryDate);
    if (exp < issue) {
      toast.error("Ngày hết hạn không được trước ngày cấp");
      return;
    }
  }

  submitting.value = true;
  try {
    const payload = {
      ...form,
      cardNumber: form.cardNumber.trim().toUpperCase(),
      id: editingId.value,
      profileId: selectedProfileId.value
    };
    const res = await axios.post('/api/insurance', payload);
    if (res.data.success) {
      toast.success(res.data.message);
      showModal.value = false;
      fetchCards();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  } finally {
    submitting.value = false;
  }
};

const deleteCard = async (id) => {
  if (!await toast.confirm("Xác nhận xóa", "Bạn có chắc chắn muốn xóa thẻ BHYT này?")) return;
  try {
    const res = await axios.delete(`/api/insurance/${id}`);
    if (res.data.success) {
      toast.success("Đã xóa thẻ BHYT");
      fetchCards();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  }
};

const copyCardNumber = async (num) => {
  if (!num) return;
  try {
    await navigator.clipboard.writeText(num);
    toast.success(`Đã sao chép: ${num}`);
  } catch (e) {
    toast.error("Không thể sao chép số thẻ");
  }
};

const formatCardNumber = (num) => {
  if (!num) return '---';
  const clean = num.replace(/\s+/g, '');
  if (clean.length === 15) {
    return `${clean.slice(0, 2)} ${clean.slice(2, 3)} ${clean.slice(3, 5)} ${clean.slice(5, 7)} ${clean.slice(7)}`;
  } else if (clean.length === 10) {
    return `${clean.slice(0, 3)} ${clean.slice(3, 6)} ${clean.slice(6)}`;
  }
  return clean;
};

const formatDate = (dateStr) => {
  if (!dateStr) return '---';
  const parts = dateStr.split('-');
  if (parts.length === 3) {
    return `${parts[2]}/${parts[1]}/${parts[0]}`;
  }
  return dateStr;
};

const getCardStatus = (expiryDate) => {
  if (!expiryDate) {
    return { 
      status: 'unknown', 
      text: 'Chưa rõ', 
      badgeClass: 'bg-secondary bg-opacity-10 text-theme-muted border-secondary border-opacity-25', 
      icon: 'bi-question-circle', 
      emblemClass: 'bg-secondary bg-opacity-10 text-theme-muted',
      stripeClass: 'bg-secondary',
      dateClass: 'text-theme-main',
      alertClass: 'text-theme-muted',
      alertText: null 
    };
  }
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const exp = new Date(expiryDate);
  exp.setHours(0, 0, 0, 0);

  const diffTime = exp.getTime() - today.getTime();
  const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));

  if (diffDays < 0) {
    return {
      status: 'expired',
      text: 'Đã hết hạn',
      badgeClass: 'bg-danger bg-opacity-10 text-danger border-danger border-opacity-25',
      icon: 'bi-x-circle-fill',
      emblemClass: 'bg-danger bg-opacity-10 text-danger',
      stripeClass: 'bg-danger',
      dateClass: 'text-danger fw-bold',
      alertClass: 'text-danger',
      alertText: `Thẻ đã hết hạn ${Math.abs(diffDays)} ngày trước`
    };
  } else if (diffDays <= 30) {
    return {
      status: 'warning',
      text: 'Sắp hết hạn',
      badgeClass: 'bg-warning bg-opacity-10 text-warning-emphasis border-warning border-opacity-25',
      icon: 'bi-exclamation-triangle-fill',
      emblemClass: 'bg-warning bg-opacity-10 text-warning-emphasis',
      stripeClass: 'bg-warning',
      dateClass: 'text-warning-emphasis fw-bold',
      alertClass: 'text-warning-emphasis',
      alertText: `Thẻ sẽ hết hạn sau ${diffDays} ngày nữa`
    };
  } else {
    return {
      status: 'active',
      text: 'Còn hiệu lực',
      badgeClass: 'bg-success bg-opacity-10 text-success border-success border-opacity-25',
      icon: 'bi-check-circle-fill',
      emblemClass: 'bg-primary bg-opacity-10 text-primary',
      stripeClass: 'bg-primary',
      dateClass: 'text-theme-main fw-bold',
      alertClass: 'text-theme-muted',
      alertText: null
    };
  }
};

onMounted(fetchCards);
</script>

<style scoped>
.insurance-page { min-height: calc(100vh - 120px); }
.border-dashed { border-style: dashed !important; border-width: 2px !important; }
.modal-overlay { position: fixed; top: 0; left: 0; right: 0; bottom: 0; background: rgba(0,0,0,0.6); backdrop-filter: blur(4px); z-index: 2000; }
.extra-small { font-size: 0.72rem; }
.border-theme { border-color: var(--border-color) !important; }
.animate-fade-in { animation: fadeIn 0.3s ease-out; }
@keyframes fadeIn { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: translateY(0); } }

.page-toolbar-actions { min-width: 320px; max-width: 520px; }
.profile-selector { width: 100%; }
.profile-select { width: 100%; min-width: 0; max-width: 100%; cursor: pointer; }
.empty-icon-wrap { width: 68px; height: 68px; border-radius: 50%; background: var(--bg-light); display: flex; align-items: center; justify-content: center; }

/* Clean Consistent Card Styling */
.bhyt-card {
  transition: transform 0.2s ease, box-shadow 0.2s ease;
  position: relative;
}

.bhyt-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 10px 20px -5px rgba(0, 0, 0, 0.08) !important;
}

.bhyt-card.card-expired {
  border-left: 3px solid #dc3545 !important;
}

.bhyt-card.card-warning {
  border-left: 3px solid #ffc107 !important;
}

.card-accent-stripe {
  height: 3px;
  width: 100%;
}

.card-emblem-box {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
}

.card-number-panel {
  transition: background-color 0.15s ease;
}

.card-number-display {
  font-size: 1.05rem;
  letter-spacing: 0.8px;
}

.copy-btn {
  font-size: 0.72rem;
  font-weight: 500;
}

.mini-qr-box {
  width: 44px;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
}

@media (max-width: 767.98px) {
  .page-toolbar-actions { width: 100%; min-width: 0; }
  .card-number-display { font-size: 0.95rem; }
}
</style>
