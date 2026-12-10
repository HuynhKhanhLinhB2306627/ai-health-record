<template>
  <div class="container-fluid py-4 px-3 px-md-4">
    <div class="profile-shell bg-theme-card rounded-4 border border-theme overflow-hidden w-100">
          <!-- Subtle clinical cover banner (no text overlapping it) -->
          <div class="profile-cover"></div>

          <!-- Profile Identity Header -->
          <div class="profile-header px-4 px-lg-5 pb-4">
            <div class="d-flex flex-column flex-sm-row align-items-sm-end justify-content-between gap-3">
              <div class="d-flex flex-column flex-sm-row align-items-center align-items-sm-end gap-3 gap-md-4 text-center text-sm-start">
                <div class="avatar-frame position-relative flex-shrink-0">
                  <img
                    v-if="user.avatar"
                    :src="avatarUrl(user.avatar)"
                    alt="Ảnh đại diện"
                    class="profile-avatar rounded-circle object-fit-cover bg-theme-light"
                  >
                  <img
                    v-else
                    :src="`https://ui-avatars.com/api/?name=${encodeURIComponent(user.fullName || 'User')}&background=2563eb&color=fff&size=240&bold=true`"
                    alt="Ảnh đại diện"
                    class="profile-avatar rounded-circle object-fit-cover bg-theme-light"
                  >
                  <label
                    v-if="canEdit"
                    class="avatar-upload-btn btn btn-primary rounded-circle d-flex align-items-center justify-content-center shadow-sm cursor-pointer"
                    title="Cập nhật ảnh đại diện"
                  >
                    <i class="bi bi-camera-fill"></i>
                    <input type="file" class="d-none" @change="handleAvatarUpload" accept="image/*">
                  </label>
                  <div v-if="uploadingAvatar" class="avatar-loading rounded-circle d-flex align-items-center justify-content-center">
                    <div class="spinner-border spinner-border-sm text-white" role="status"></div>
                  </div>
                </div>

                <div class="pb-sm-1 min-width-0">
                  <h3 class="profile-name fw-bold text-theme-main mb-2" :title="user.fullName || 'Người dùng'">
                    {{ user.fullName || 'Người dùng' }}
                  </h3>
                  <div class="d-flex flex-wrap align-items-center justify-content-center justify-content-sm-start gap-2">
                    <span v-if="user.bloodType" class="blood-badge">
                      <i class="bi bi-droplet-fill"></i>Nhóm máu {{ user.bloodType }}
                    </span>
                    <span v-if="user.gender" class="meta-chip">
                      {{ user.gender }}
                    </span>
                  </div>
                </div>
              </div>

              <div v-if="canEdit" class="d-flex justify-content-center justify-content-sm-end pb-sm-1 flex-shrink-0">
                <button
                  type="button"
                  class="btn rounded-pill px-4 py-2 fw-semibold d-inline-flex align-items-center gap-2"
                  :class="isEditing ? 'btn-outline-secondary' : 'btn-primary shadow-sm'"
                  @click="toggleEdit"
                >
                  <i class="bi" :class="isEditing ? 'bi-x-lg' : 'bi-pencil-square'"></i>
                  <span>{{ isEditing ? 'Hủy bỏ' : 'Chỉnh sửa hồ sơ' }}</span>
                </button>
              </div>
            </div>
          </div>

          <!-- Content Body -->
          <div class="border-top border-theme px-4 px-lg-5 py-4">
            <div class="row g-4 align-items-start">
              <!-- Left Column: Personal Info & Chronic Conditions -->
              <div class="col-lg-8">
                <div class="d-flex align-items-center justify-content-between mb-4">
                  <h5 class="section-heading fw-bold text-theme-main mb-0 d-flex align-items-center gap-2">
                    <i class="bi bi-person-vcard text-primary"></i>
                    <span>{{ isEditing ? 'Cập nhật thông tin hồ sơ' : 'Thông tin cá nhân' }}</span>
                  </h5>
                </div>

                <!-- View Mode -->
                <div v-if="!isEditing">
                  <div class="row g-3">
                    <div class="col-sm-6">
                      <div class="info-item">
                        <div class="info-icon"><i class="bi bi-person"></i></div>
                        <div class="min-width-0 flex-grow-1">
                          <div class="info-label">Họ và tên</div>
                          <div class="info-value info-value-wrap">{{ user.fullName || '---' }}</div>
                        </div>
                      </div>
                    </div>

                    <div class="col-sm-6">
                      <div class="info-item">
                        <div class="info-icon"><i class="bi bi-envelope"></i></div>
                        <div class="min-width-0 flex-grow-1">
                          <div class="info-label">Email liên hệ</div>
                          <div class="info-value info-value-wrap">{{ user.email || '---' }}</div>
                        </div>
                      </div>
                    </div>

                    <div class="col-sm-6">
                      <div class="info-item">
                        <div class="info-icon"><i class="bi bi-telephone"></i></div>
                        <div class="min-width-0 flex-grow-1">
                          <div class="info-label">Số điện thoại</div>
                          <div class="info-value tabular-nums">{{ user.phone || 'Chưa cập nhật' }}</div>
                        </div>
                      </div>
                    </div>

                    <div class="col-sm-6">
                      <div class="info-item">
                        <div class="info-icon"><i class="bi bi-calendar3"></i></div>
                        <div class="min-width-0 flex-grow-1">
                          <div class="info-label">Ngày sinh</div>
                          <div class="info-value tabular-nums">{{ formatDate(user.dob) }}</div>
                        </div>
                      </div>
                    </div>

                    <div class="col-sm-6">
                      <div class="info-item">
                        <div class="info-icon info-icon-danger"><i class="bi bi-droplet"></i></div>
                        <div class="min-width-0 flex-grow-1">
                          <div class="info-label">Nhóm máu</div>
                          <div class="mt-1">
                            <span v-if="user.bloodType" class="blood-badge">
                              <i class="bi bi-droplet-fill"></i>{{ user.bloodType }}
                            </span>
                            <span v-else class="info-value text-theme-muted fw-normal">Chưa rõ</span>
                          </div>
                        </div>
                      </div>
                    </div>

                    <div class="col-sm-6">
                      <div class="info-item">
                        <div class="info-icon"><i class="bi bi-gender-ambiguous"></i></div>
                        <div class="min-width-0 flex-grow-1">
                          <div class="info-label">Giới tính</div>
                          <div class="info-value">{{ user.gender || 'Chưa cập nhật' }}</div>
                        </div>
                      </div>
                    </div>
                  </div>

                  <!-- Chronic Conditions -->
                  <div class="border-top border-theme pt-4 mt-4">
                    <div class="info-label mb-2">Tình trạng bệnh lý mãn tính</div>
                    <div v-if="medicalHistoryTags.length > 0" class="d-flex flex-wrap gap-2">
                      <span v-for="tag in medicalHistoryTags" :key="tag" class="condition-chip">
                        <i class="bi bi-heart-pulse-fill"></i>
                        <span>{{ tag }}</span>
                      </span>
                    </div>
                    <p v-else class="text-theme-muted small mb-0 fst-italic">Không ghi nhận bệnh lý mãn tính</p>
                  </div>
                </div>

                <!-- Edit Mode -->
                <form v-else @submit.prevent="saveProfile" class="row g-3">
                  <div class="col-md-6">
                    <label class="form-label profile-form-label">Họ và tên</label>
                    <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="editForm.fullName" required>
                  </div>
                  <div class="col-md-6">
                    <label class="form-label profile-form-label">Ngày sinh</label>
                    <SmartDateInput class="form-control bg-theme-light text-theme-main border-theme" v-model="editForm.dob" min="1900-01-01" :max="todayStr" />
                  </div>
                  <div class="col-md-6">
                    <label class="form-label profile-form-label">Số điện thoại</label>
                    <input type="tel" class="form-control bg-theme-light text-theme-main border-theme" v-model="editForm.phone" placeholder="Nhập số điện thoại">
                  </div>
                  <div class="col-md-3">
                    <label class="form-label profile-form-label">Giới tính</label>
                    <select class="form-select bg-theme-light text-theme-main border-theme" v-model="editForm.gender">
                      <option value="Nam">Nam</option>
                      <option value="Nữ">Nữ</option>
                      <option value="Khác">Khác</option>
                    </select>
                  </div>
                  <div class="col-md-3">
                    <label class="form-label profile-form-label">Nhóm máu</label>
                    <select class="form-select bg-theme-light text-theme-main border-theme" v-model="editForm.bloodType">
                      <option v-for="type in ['A+', 'A-', 'B+', 'B-', 'O+', 'O-', 'AB+', 'AB-']" :key="type" :value="type">{{ type }}</option>
                    </select>
                  </div>
                  <div class="col-12">
                    <label class="form-label profile-form-label">Bệnh mãn tính <span class="text-theme-muted fw-normal">(cách nhau bởi dấu phẩy)</span></label>
                    <textarea class="form-control bg-theme-light text-theme-main border-theme" rows="3" v-model="editForm.chronicConditions" placeholder="VD: Tiểu đường, Cao huyết áp..."></textarea>
                  </div>
                  <div class="col-12 d-flex flex-wrap justify-content-end gap-2 pt-2">
                    <button type="button" class="btn btn-outline-secondary rounded-pill px-4" @click="toggleEdit" :disabled="saving">
                      Hủy bỏ
                    </button>
                    <button type="submit" class="btn btn-primary rounded-pill px-4 shadow-sm fw-semibold" :disabled="saving">
                      <span v-if="saving" class="spinner-border spinner-border-sm me-2"></span>
                      Lưu thay đổi
                    </button>
                  </div>
                </form>
              </div>

              <!-- Right Column: BMI Summary Panel -->
              <div class="col-lg-4 border-start-lg border-theme">
                <div class="bmi-panel bg-theme-light rounded-4 p-4 border border-theme">
                  <div class="d-flex justify-content-between align-items-center mb-3">
                    <span class="info-label mb-0">Chỉ số BMI</span>
                    <span class="bmi-status-pill" :class="bmiToneClass">{{ bmiStatus }}</span>
                  </div>

                  <div class="d-flex align-items-baseline gap-2 mb-3">
                    <span class="bmi-number fw-bold text-theme-main tabular-nums">{{ hasBodyMetrics ? bmi : '--' }}</span>
                    <span class="text-theme-muted small">kg/m²</span>
                  </div>

                  <!-- 4-zone BMI reference scale -->
                  <div class="bmi-scale-wrapper mb-4">
                    <div class="bmi-scale-track">
                      <span class="bmi-seg seg-under"></span>
                      <span class="bmi-seg seg-normal"></span>
                      <span class="bmi-seg seg-over"></span>
                      <span class="bmi-seg seg-obese"></span>
                      <span
                        v-if="hasBodyMetrics"
                        class="bmi-marker"
                        :style="{ left: bmiMarkerPercent + '%' }"
                        :title="`BMI: ${bmi}`"
                      ></span>
                    </div>
                    <div class="d-flex justify-content-between bmi-scale-labels tabular-nums mt-1">
                      <span>15</span>
                      <span>18.5</span>
                      <span>25</span>
                      <span>30</span>
                      <span>35+</span>
                    </div>
                  </div>

                  <div class="row g-2 mb-3">
                    <div class="col-6">
                      <div class="metric-box bg-theme-card rounded-3 border border-theme">
                        <div class="metric-box-label">Cân nặng</div>
                        <div class="metric-box-value text-theme-main tabular-nums">
                          {{ user.weight ? `${user.weight} kg` : '---' }}
                        </div>
                      </div>
                    </div>
                    <div class="col-6">
                      <div class="metric-box bg-theme-card rounded-3 border border-theme">
                        <div class="metric-box-label">Chiều cao</div>
                        <div class="metric-box-value text-theme-main tabular-nums">
                          {{ user.height ? `${user.height} cm` : '---' }}
                        </div>
                      </div>
                    </div>
                  </div>

                  <router-link :to="bodyMetricsLink" class="bmi-update-link d-inline-flex align-items-center gap-1 fw-semibold text-decoration-none">
                    <span>Cập nhật chỉ số cơ thể</span>
                    <i class="bi bi-arrow-right"></i>
                  </router-link>
                </div>
              </div>
            </div>
          </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import axios from 'axios';
import { useAuthStore } from '../stores/auth';
import { toast } from '@/utils/toast';
import SmartDateInput from '@/components/common/SmartDateInput.vue';

const route = useRoute();
const authStore = useAuthStore();
const isEditing = ref(false);
const saving = ref(false);
const uploadingAvatar = ref(false);
const canEdit = ref(true); 


const avatarUrl = (avatar) => {
  if (!avatar) return null;
  if (avatar.startsWith('http')) return avatar;
  const baseUrl = axios.defaults.baseURL || '';
  if (avatar.startsWith('/uploads/')) return baseUrl + avatar;
  if (avatar.startsWith('uploads/')) return baseUrl + '/' + avatar;
  return baseUrl + '/uploads/' + avatar;
};

const user = reactive({
  id: null, profileName: '', fullName: '', dob: '', email: '', phone: '', height: 0, weight: 0, 
  gender: '', bloodType: '', chronicConditions: '', avatar: null, isOwner: true
});

const editForm = reactive({
  profileName: '', fullName: '', dob: '', phone: '', gender: '', bloodType: '', chronicConditions: ''
});

const fetchProfile = async () => {
  try {
    const profileId = route.params.id;
    let url = '/api/user-profile/me';
    if (profileId && profileId !== 'me') {
      url = `/api/user-profile/${profileId}`;
    }
    
    const response = await axios.get(url);
    const data = response.data;
    Object.assign(user, data);
    user.dob = data.dob || data.dateOfBirth || '';
    user.phone = data.phone || data.emergencyContactPhone || '';
    
    
    canEdit.value = data.canEdit !== false; 

    
    if (!profileId || profileId === 'me') {
      authStore.updateUser({
        fullName: data.fullName,
        avatar: data.avatar
      });
    }
  } catch (err) { console.error("Lỗi tải hồ sơ:", err); }
};

const toggleEdit = () => {
  if (!isEditing.value) {
    
    Object.assign(editForm, {
      profileName: user.profileName,
      fullName: user.fullName,
      dob: user.dob,
      phone: user.phone,
      gender: user.gender,
      bloodType: user.bloodType,
      chronicConditions: user.chronicConditions
    });
  }
  isEditing.value = !isEditing.value;
};

const saveProfile = async () => {
  saving.value = true;
  try {
    const profileId = route.params.id;
    const payload = {
      profileName: editForm.profileName,
      fullName: editForm.fullName,
      dateOfBirth: editForm.dob || null,
      gender: editForm.gender,
      bloodType: editForm.bloodType,
      chronicConditions: editForm.chronicConditions,
      emergencyContactPhone: editForm.phone
    };
    let url = '/api/user-profile/update';
    if (profileId && profileId !== 'me') {
      url = `/api/user-profile/${profileId}`;
      const res = await axios.put(url, payload);
      if (res.data.success) {
        await fetchProfile();
        isEditing.value = false;
        toast.success("Đã cập nhật hồ sơ thành công!");
      }
    } else {
      const res = await axios.post(url, payload);
      if (res.data.success) {
        await fetchProfile();
        isEditing.value = false;
        
        
        authStore.updateUser({ fullName: editForm.fullName });
        
        toast.success("Đã cập nhật hồ sơ thành công!");
      }
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  } finally { saving.value = false; }
};

const handleAvatarUpload = async (e) => {
  const file = e.target.files[0];
  if (!file) return;

  const formData = new FormData();
  formData.append('file', file);

  uploadingAvatar.value = true;
  try {
    const profileId = route.params.id;
    let url = '/api/user-profile/upload-avatar';
    
    if (profileId && profileId !== 'me') {
      toast.warning("Tính năng cập nhật ảnh cho hồ sơ phụ đang được hoàn thiện.");
      uploadingAvatar.value = false;
      return;
    }
    
    const res = await axios.post(url, formData);
    if (res.data.success) {
      user.avatar = res.data.avatar;
      
      authStore.updateUser({ avatar: res.data.avatar });
    }
  } catch (err) {
    toast.error("Lỗi tải ảnh: " + err.message);
  } finally { uploadingAvatar.value = false; }
};

const medicalHistoryTags = computed(() => {
  if (!user.chronicConditions) return [];
  return user.chronicConditions.split(',').map(s => s.trim()).filter(s => s);
});

const hasBodyMetrics = computed(() => Number(user.height) > 0 && Number(user.weight) > 0);

const bmi = computed(() => {
  if (!hasBodyMetrics.value) return 0;
  const h = user.height / 100;
  return (user.weight / (h * h)).toFixed(1);
});

const bmiStatus = computed(() => {
  if (!hasBodyMetrics.value) return 'Chưa có dữ liệu';
  const val = parseFloat(bmi.value);
  if (val < 18.5) return 'Gầy';
  if (val < 25) return 'Bình thường';
  if (val < 30) return 'Tiền béo phì';
  return 'Béo phì';
});

const bmiToneClass = computed(() => {
  if (!hasBodyMetrics.value) return 'bmi-tone-neutral';
  const val = parseFloat(bmi.value);
  if (val < 18.5) return 'bmi-tone-info';
  if (val < 25) return 'bmi-tone-success';
  if (val < 30) return 'bmi-tone-warning';
  return 'bmi-tone-danger';
});

const bmiMarkerPercent = computed(() => {
  const val = parseFloat(bmi.value);
  if (!val) return 0;
  let pct = 0;
  if (val <= 15) pct = 0;
  else if (val <= 18.5) pct = ((val - 15) / (18.5 - 15)) * 25;
  else if (val <= 25) pct = 25 + ((val - 18.5) / (25 - 18.5)) * 25;
  else if (val <= 30) pct = 50 + ((val - 25) / (30 - 25)) * 25;
  else if (val <= 35) pct = 75 + ((val - 30) / (35 - 30)) * 25;
  else pct = 100;
  return Math.max(2, Math.min(98, pct));
});

const bodyMetricsLink = computed(() => {
  const profileId = route.params.id;
  if (profileId && profileId !== 'me') {
    return `/body-metrics?profileId=${profileId}`;
  }
  return '/body-metrics';
});

const todayStr = new Date().toLocaleDateString('en-CA');

const formatDate = (dateStr) => {
  if (!dateStr) return '---';
  const m = String(dateStr).match(/^(\d{4})-(\d{2})-(\d{2})/);
  if (m) return `${m[3]}/${m[2]}/${m[1]}`;
  const d = new Date(dateStr);
  return Number.isNaN(d.getTime()) ? '---' : d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
};

onMounted(fetchProfile);
</script>

<style scoped>
.profile-shell {
  box-shadow: 0 4px 20px rgba(15, 23, 42, 0.05);
}

.profile-cover {
  height: 108px;
  background: linear-gradient(120deg, #dbeafe 0%, #e0f2fe 55%, #ecfeff 100%);
  border-bottom: 1px solid var(--border-color);
  position: relative;
}

.profile-cover::after {
  content: '';
  position: absolute;
  inset: 0;
  background: radial-gradient(circle at 85% 25%, rgba(13, 110, 253, 0.14), transparent 55%);
  pointer-events: none;
}

[data-bs-theme="dark"] .profile-cover {
  background: linear-gradient(120deg, rgba(59, 130, 246, 0.2) 0%, rgba(14, 165, 233, 0.14) 55%, rgba(6, 182, 212, 0.12) 100%);
}

.profile-header {
  position: relative;
  z-index: 1;
}

.avatar-frame {
  margin-top: -54px;
  width: 116px;
  height: 116px;
}

.profile-avatar {
  width: 116px;
  height: 116px;
  border: 4px solid var(--bg-card);
  box-shadow: 0 8px 20px rgba(15, 23, 42, 0.12);
  display: block;
}

.avatar-upload-btn {
  position: absolute;
  right: 2px;
  bottom: 2px;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 2px solid var(--bg-card);
  font-size: 0.85rem;
  transition: transform 0.2s ease;
}

.avatar-upload-btn:hover {
  transform: scale(1.08);
}

.avatar-loading {
  position: absolute;
  inset: 4px;
  background: rgba(15, 23, 42, 0.45);
}

.profile-name {
  font-size: 1.4rem;
  letter-spacing: -0.02em;
  line-height: 1.25;
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  font-size: 0.78rem;
  font-weight: 500;
  color: var(--text-muted);
  background: var(--bg-light);
  border: 1px solid var(--border-color);
  border-radius: 999px;
  padding: 0.2rem 0.65rem;
}

.blood-badge {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  font-size: 0.78rem;
  font-weight: 600;
  color: #dc2626;
  background: rgba(239, 68, 68, 0.1);
  border: 1px solid rgba(239, 68, 68, 0.25);
  border-radius: 999px;
  padding: 0.2rem 0.7rem;
}

[data-bs-theme="dark"] .blood-badge {
  color: #f87171;
  background: rgba(239, 68, 68, 0.16);
  border-color: rgba(239, 68, 68, 0.32);
}

.section-heading {
  font-size: 1.05rem;
  letter-spacing: -0.01em;
}

.info-item {
  display: flex;
  align-items: flex-start;
  gap: 0.75rem;
  padding: 0.55rem 0.6rem;
  border-radius: 12px;
  transition: background-color 0.18s ease;
}

.info-item:hover {
  background-color: var(--bg-light);
}

.info-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: rgba(13, 110, 253, 0.08);
  color: var(--primary-color);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 0.95rem;
}

.info-icon-danger {
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
}

[data-bs-theme="dark"] .info-icon {
  background: rgba(59, 130, 246, 0.15);
}

[data-bs-theme="dark"] .info-icon-danger {
  background: rgba(239, 68, 68, 0.15);
  color: #f87171;
}

.info-label {
  font-size: 0.72rem;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  color: var(--text-muted);
  margin-bottom: 0.2rem;
}

.info-value {
  font-size: 0.94rem;
  font-weight: 600;
  color: var(--text-main);
  line-height: 1.4;
}

.info-value-wrap {
  overflow-wrap: anywhere;
  word-break: break-word;
}

.condition-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.4rem 0.85rem;
  border-radius: 10px;
  font-size: 0.84rem;
  font-weight: 500;
  color: #b45309;
  background: #fffbeb;
  border: 1px solid #fde68a;
}

.condition-chip i {
  font-size: 0.82rem;
  color: #d97706;
}

[data-bs-theme="dark"] .condition-chip {
  color: #fcd34d;
  background: rgba(245, 158, 11, 0.14);
  border-color: rgba(245, 158, 11, 0.3);
}

[data-bs-theme="dark"] .condition-chip i {
  color: #fbbf24;
}

@media (min-width: 992px) {
  .border-start-lg {
    border-left: 1px solid var(--border-color);
  }
}

.bmi-number {
  font-size: 2.1rem;
  line-height: 1;
  letter-spacing: -0.03em;
}

.bmi-status-pill {
  font-size: 0.75rem;
  font-weight: 600;
  padding: 0.25rem 0.65rem;
  border-radius: 999px;
}

.bmi-tone-success {
  color: #047857;
  background: rgba(16, 185, 129, 0.14);
}

.bmi-tone-info {
  color: #0369a1;
  background: rgba(14, 165, 233, 0.14);
}

.bmi-tone-warning {
  color: #b45309;
  background: rgba(245, 158, 11, 0.16);
}

.bmi-tone-danger {
  color: #b91c1c;
  background: rgba(239, 68, 68, 0.14);
}

.bmi-tone-neutral {
  color: var(--text-muted);
  background: var(--bg-card);
  border: 1px solid var(--border-color);
}

[data-bs-theme="dark"] .bmi-tone-success { color: #34d399; }
[data-bs-theme="dark"] .bmi-tone-info { color: #38bdf8; }
[data-bs-theme="dark"] .bmi-tone-warning { color: #fbbf24; }
[data-bs-theme="dark"] .bmi-tone-danger { color: #f87171; }

.bmi-scale-track {
  position: relative;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 3px;
  height: 8px;
  border-radius: 999px;
}

.bmi-seg {
  border-radius: 999px;
  height: 100%;
}

.seg-under { background: #38bdf8; }
.seg-normal { background: #10b981; }
.seg-over { background: #f59e0b; }
.seg-obese { background: #ef4444; }

.bmi-marker {
  position: absolute;
  top: 50%;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: var(--bg-card);
  border: 3px solid var(--text-main);
  transform: translate(-50%, -50%);
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.25);
  transition: left 0.3s ease;
}

.bmi-scale-labels {
  font-size: 0.7rem;
  color: var(--text-muted);
}

.metric-box {
  padding: 0.65rem 0.75rem;
}

.metric-box-label {
  font-size: 0.72rem;
  color: var(--text-muted);
  margin-bottom: 0.15rem;
}

.metric-box-value {
  font-size: 0.95rem;
  font-weight: 700;
}

.profile-form-label {
  font-size: 0.84rem;
  font-weight: 600;
  color: var(--text-main);
}

.bmi-update-link {
  font-size: 0.85rem;
  color: var(--primary-color);
  transition: gap 0.2s ease, opacity 0.2s ease;
}

.bmi-update-link:hover {
  gap: 0.5rem !important;
  opacity: 0.85;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.cursor-pointer {
  cursor: pointer;
}

.object-fit-cover {
  object-fit: cover;
}

.border-theme {
  border-color: var(--border-color) !important;
}
</style>
