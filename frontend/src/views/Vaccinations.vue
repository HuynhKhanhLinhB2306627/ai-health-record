<template>
  <div class="container-fluid py-2 animate-fade-in vaccinations-page">
    <!-- Thanh tiêu đề & Chọn hồ sơ -->
    <div class="d-flex justify-content-between align-items-center mb-4 page-toolbar flex-wrap gap-3">
      <div>
        <h3 class="fw-bold mb-1 text-theme-main d-flex align-items-center">
          <i class="bi bi-shield-check text-success me-2"></i>Sổ tiêm chủng & Lịch hẹn vắc-xin
        </h3>
        <p class="text-theme-muted small mb-0">Theo dõi phác đồ tiêm ngừa, ngày hẹn mũi tiếp theo và nhắc lịch tự động</p>
      </div>

      <div class="d-flex align-items-center gap-2 flex-wrap page-toolbar-actions">
        <!-- Chọn hồ sơ -->
        <div class="profile-selector shadow-sm rounded-pill bg-theme-card ps-3 pe-2 py-1 border border-theme d-flex align-items-center">
          <i class="bi bi-person-circle text-primary me-2"></i>
          <select 
            class="form-select border-0 bg-transparent fw-semibold text-theme-main profile-select py-0" 
            v-model="selectedProfileId" 
            @change="fetchVaccinations" 
            style="box-shadow: none;"
          >
            <option v-for="p in profiles" :key="p.id" :value="p.id" class="bg-theme-card text-theme-main">
              {{ p.fullName }} ({{ p.profileName }})
            </option>
          </select>
        </div>

        <!-- Nút Tra cứu Lịch khuyến nghị Bộ Y tế -->
        <button class="btn btn-outline-success shadow-sm rounded-pill px-3 py-1.5 fw-bold d-inline-flex align-items-center" @click="showGuideModal = true">
          <i class="bi bi-journal-medical me-1.5"></i> Lịch tiêm chuẩn
        </button>

        <!-- Nút Thêm mũi tiêm -->
        <button v-if="canEdit" class="btn btn-primary shadow-sm rounded-pill px-3 py-1.5 fw-bold d-inline-flex align-items-center" @click="openCreateModal">
          <i class="bi bi-plus-circle me-1.5"></i> Thêm mũi tiêm
        </button>
      </div>
    </div>

    <!-- 3 Thẻ thống kê tổng quan -->
    <div class="row g-3 mb-4">
      <div class="col-12 col-md-4">
        <div class="card bg-theme-card border border-theme shadow-sm rounded-4 p-3 hover-lift">
          <div class="d-flex align-items-center justify-content-between">
            <div>
              <div class="text-theme-muted small fw-bold text-uppercase">Đã tiêm phòng</div>
              <h3 class="fw-bold text-success mb-0 mt-1">{{ completedCount }} <small class="fs-6 fw-normal text-muted">mũi</small></h3>
            </div>
            <div class="bg-success bg-opacity-10 text-success p-3 rounded-4">
              <i class="bi bi-shield-fill-check fs-3"></i>
            </div>
          </div>
        </div>
      </div>

      <div class="col-12 col-md-4">
        <div class="card bg-theme-card border border-theme shadow-sm rounded-4 p-3 hover-lift">
          <div class="d-flex align-items-center justify-content-between">
            <div>
              <div class="text-theme-muted small fw-bold text-uppercase">Sắp tới hạn tiêm</div>
              <h3 class="fw-bold text-primary mb-0 mt-1">{{ upcomingCount }} <small class="fs-6 fw-normal text-muted">mũi hẹn</small></h3>
            </div>
            <div class="bg-primary bg-opacity-10 text-primary p-3 rounded-4">
              <i class="bi bi-calendar-event-fill fs-3"></i>
            </div>
          </div>
        </div>
      </div>

      <div class="col-12 col-md-4">
        <div class="card bg-theme-card border border-theme shadow-sm rounded-4 p-3 hover-lift">
          <div class="d-flex align-items-center justify-content-between">
            <div>
              <div class="text-theme-muted small fw-bold text-uppercase">Cần tiêm lại / Trễ hạn</div>
              <h3 class="fw-bold text-danger mb-0 mt-1">{{ overdueCount }} <small class="fs-6 fw-normal text-muted">mũi</small></h3>
            </div>
            <div class="bg-danger bg-opacity-10 text-danger p-3 rounded-4">
              <i class="bi bi-exclamation-triangle-fill fs-3"></i>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Thanh tìm kiếm & Bộ lọc trạng thái -->
    <div class="card bg-theme-card border border-theme shadow-sm rounded-4 p-3 mb-4">
      <div class="row g-3 align-items-center">
        <div class="col-12 col-md-6 col-lg-5">
          <div class="input-group">
            <span class="input-group-text bg-theme-light border-theme text-theme-muted"><i class="bi bi-search"></i></span>
            <input 
              type="text" 
              class="form-control bg-theme-light text-theme-main border-theme" 
              v-model="searchQuery" 
              placeholder="Tìm theo tên vắc-xin, bệnh phòng ngừa, nơi tiêm, số lô..."
            >
            <button v-if="searchQuery" class="btn bg-theme-light border-theme border-start-0 text-theme-muted" @click="searchQuery = ''">
              <i class="bi bi-x-circle-fill"></i>
            </button>
          </div>
        </div>

        <div class="col-12 col-md-6 col-lg-7">
          <div class="d-flex align-items-center gap-1.5 flex-wrap">
            <button 
              class="btn btn-sm rounded-pill px-3 fw-semibold transition-all" 
              :class="filterTab === 'ALL' ? 'btn-primary' : 'btn-outline-secondary'"
              @click="filterTab = 'ALL'"
            >
              Tất cả ({{ vaccinations.length }})
            </button>
            <button 
              class="btn btn-sm rounded-pill px-3 fw-semibold transition-all" 
              :class="filterTab === 'COMPLETED' ? 'btn-success' : 'btn-outline-secondary'"
              @click="filterTab = 'COMPLETED'"
            >
              Đã tiêm ({{ completedCount }})
            </button>
            <button 
              class="btn btn-sm rounded-pill px-3 fw-semibold transition-all" 
              :class="filterTab === 'UPCOMING' ? 'btn-primary' : 'btn-outline-secondary'"
              @click="filterTab = 'UPCOMING'"
            >
              Sắp tới hẹn ({{ upcomingCount }})
            </button>
            <button 
              class="btn btn-sm rounded-pill px-3 fw-semibold transition-all" 
              :class="filterTab === 'OVERDUE' ? 'btn-danger' : 'btn-outline-secondary'"
              @click="filterTab = 'OVERDUE'"
            >
              Quá hạn ({{ overdueCount }})
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Trạng thái tải dữ liệu -->
    <div v-if="loading" class="text-center py-5">
      <div class="spinner-border text-primary" role="status"></div>
      <p class="mt-2 text-theme-muted small">Đang tải sổ tiêm chủng...</p>
    </div>

    <!-- Trạng thái trống -->
    <div v-else-if="filteredVaccinations.length === 0" class="text-center py-5 bg-theme-card rounded-4 shadow-sm border border-dashed border-theme">
      <div class="p-3 d-inline-block rounded-circle bg-theme-light mb-3">
        <i class="bi bi-shield-slash display-5 text-theme-muted opacity-50"></i>
      </div>
      <h5 class="fw-bold text-theme-main mb-1">Không tìm thấy dữ liệu tiêm chủng</h5>
      <p class="text-theme-muted small mb-3">
        {{ searchQuery ? 'Không có mũi tiêm nào khớp với từ khóa tìm kiếm.' : 'Chưa có dữ liệu tiêm chủng cho hồ sơ này.' }}
      </p>
      <button v-if="canEdit" class="btn btn-primary rounded-pill px-4 fw-bold shadow-sm" @click="openCreateModal">
        <i class="bi bi-plus-circle me-1.5"></i> Thêm mũi tiêm đầu tiên
      </button>
    </div>

    <!-- Lưới thẻ mũi tiêm (Cards Grid) -->
    <div v-else class="row row-cols-1 row-cols-md-2 row-cols-lg-3 g-4">
      <div class="col" v-for="vac in filteredVaccinations" :key="vac.id">
        <div class="card bg-theme-card h-100 shadow-sm border border-theme rounded-4 overflow-hidden hover-lift d-flex flex-column justify-content-between">
          <div class="card-body p-4">
            <!-- Header thẻ: Icon y tế + Badge trạng thái + Menu 3 chấm -->
            <div class="d-flex justify-content-between align-items-start mb-3">
              <div class="p-2.5 rounded-3 d-flex align-items-center justify-content-center" :class="getCardIconBg(vac)">
                <i class="bi bi-shield-fill-check fs-4"></i>
              </div>

              <div class="d-flex align-items-center gap-2">
                <!-- Badge trạng thái mũi tiêm -->
                <span class="badge rounded-pill extra-small px-2.5 py-1" :class="getStatusBadgeClass(vac)">
                  {{ getStatusText(vac) }}
                </span>

                <!-- Menu thao tác -->
                <div v-if="canEdit" class="dropdown">
                  <button class="btn btn-light bg-theme-light text-theme-main btn-sm rounded-circle border border-theme p-1" data-bs-toggle="dropdown" style="width: 30px; height: 30px;">
                    <i class="bi bi-three-dots-vertical"></i>
                  </button>
                  <ul class="dropdown-menu dropdown-menu-end shadow-lg border border-theme p-2 bg-theme-card">
                    <li v-if="vac.status === 'COMPLETED' && !hasSubsequentDose(vac)">
                      <button class="dropdown-item rounded-2 text-primary fw-semibold" @click="createNextDoseFrom(vac)">
                        <i class="bi bi-calendar-plus me-2"></i>Lên lịch hẹn Mũi {{ (vac.doseNumber || 1) + 1 }}
                      </button>
                    </li>
                    <li v-if="vac.status === 'SCHEDULED'">
                      <button class="dropdown-item rounded-2 text-success fw-semibold" @click="openQuickComplete(vac)">
                        <i class="bi bi-check-circle me-2"></i>Đã tiêm
                      </button>
                    </li>
                    <li>
                      <button class="dropdown-item rounded-2 text-theme-main" @click="editVaccination(vac)">
                        <i class="bi bi-pencil me-2"></i>Sửa thông tin
                      </button>
                    </li>
                    <li><hr class="dropdown-divider my-1"></li>
                    <li>
                      <button class="dropdown-item text-danger rounded-2" @click="deleteVaccination(vac.id)">
                        <i class="bi bi-trash me-2"></i>Xóa mũi tiêm
                      </button>
                    </li>
                  </ul>
                </div>
              </div>
            </div>

            <!-- Tên Vắc-xin & Bệnh phòng ngừa -->
            <h5 class="fw-bold text-theme-main mb-1 text-truncate" :title="vac.vaccineName">
              {{ vac.vaccineName }}
            </h5>

            <div class="mb-3 d-flex align-items-center gap-2 flex-wrap">
              <span class="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25 rounded-pill extra-small px-2 py-0.5">
                Mũi thứ: {{ vac.doseNumber || 1 }}
              </span>
              <span v-if="vac.diseasePrevented" class="badge bg-secondary bg-opacity-10 text-theme-muted border border-theme rounded-pill extra-small px-2 py-0.5 text-truncate" style="max-width: 190px;" :title="vac.diseasePrevented">
                Phòng: {{ vac.diseasePrevented }}
              </span>
            </div>

            <!-- Chi tiết ngày tiêm & Nơi tiêm -->
            <div class="d-flex flex-column gap-2 text-theme-muted small mb-3">
              <div class="d-flex align-items-center justify-content-between flex-wrap gap-1">
                <div class="d-flex align-items-center gap-2">
                  <i :class="vac.status === 'SCHEDULED' ? 'bi bi-calendar-event text-primary' : 'bi bi-calendar-check text-success'" class="flex-shrink-0"></i>
                  <span>
                    <strong>{{ vac.status === 'SCHEDULED' ? 'Ngày hẹn tiêm:' : 'Ngày tiêm:' }}</strong> 
                    {{ formatDate(vac.vaccinationDate) }}
                  </span>
                </div>
                <span 
                  v-if="vac.status === 'SCHEDULED' && vac.vaccinationDate" 
                  class="badge extra-small px-2 py-0.5 rounded-pill fw-semibold"
                  :class="getRemainingBadgeClass(vac.vaccinationDate)"
                >
                  <i class="bi bi-hourglass-split me-1"></i>{{ getRemainingDaysText(vac.vaccinationDate) }}
                </span>
              </div>

              <div class="d-flex align-items-center gap-2">
                <i class="bi bi-geo-alt text-primary flex-shrink-0"></i>
                <span class="text-truncate" :title="vac.location || 'Chưa cập nhật nơi tiêm'">
                  <strong>Nơi tiêm:</strong> {{ vac.location || 'Chưa cập nhật' }}
                </span>
              </div>

              <div v-if="vac.lotNumber || vac.manufacturer" class="d-flex align-items-center gap-2 extra-small text-theme-muted">
                <i class="bi bi-tag flex-shrink-0"></i>
                <span class="text-truncate">
                  <span v-if="vac.lotNumber">Lô: <strong>{{ vac.lotNumber }}</strong></span>
                  <span v-if="vac.lotNumber && vac.manufacturer"> | </span>
                  <span v-if="vac.manufacturer">NSX: {{ vac.manufacturer }}</span>
                </span>
              </div>
            </div>

            <!-- Hộp cảnh báo Mũi hẹn tiếp theo (Next dose box) -->
            <div 
              v-if="vac.nextDoseDate && !hasSubsequentDose(vac)" 
              class="p-2.5 rounded-3 border mb-3 d-flex align-items-center justify-content-between flex-wrap gap-2"
              :class="getNextDoseBoxClass(vac)"
            >
              <div class="d-flex align-items-center gap-2">
                <i class="bi bi-clock-history fs-5"></i>
                <div>
                  <div class="extra-small fw-bold">Hẹn mũi tiếp theo (Mũi {{ (vac.doseNumber || 1) + 1 }}):</div>
                  <div class="fw-bold small">{{ formatDate(vac.nextDoseDate) }}</div>
                </div>
              </div>
              <span class="badge extra-small px-2 py-1" :class="getNextDoseBadgeClass(vac)">
                {{ getNextDoseRemainingText(vac.nextDoseDate) }}
              </span>
            </div>

            <!-- Hộp cảnh báo đếm ngược ngày hẹn (Dành cho mũi SCHEDULED) -->
            <div 
              v-if="vac.status === 'SCHEDULED' && vac.vaccinationDate" 
              class="p-2.5 rounded-3 border mb-3 d-flex align-items-center justify-content-between flex-wrap gap-2"
              :class="getScheduledBoxClass(vac.vaccinationDate)"
            >
              <div class="d-flex align-items-center gap-2">
                <i class="bi bi-clock-history fs-5"></i>
                <div>
                  <div class="extra-small fw-bold">Thời gian đến hẹn:</div>
                  <div class="fw-bold small">{{ formatDate(vac.vaccinationDate) }}</div>
                </div>
              </div>
              <span class="badge extra-small px-2.5 py-1 rounded-pill fw-bold" :class="getRemainingBadgeClass(vac.vaccinationDate)">
                <i class="bi bi-hourglass-split me-1"></i>{{ getRemainingDaysText(vac.vaccinationDate) }}
              </span>
            </div>

            <!-- Phản ứng sau tiêm nếu có -->
            <div v-if="vac.reactionNotes" class="p-2 rounded-3 bg-theme-light border border-theme extra-small text-theme-muted">
              <div class="fw-bold text-theme-main mb-0.5"><i class="bi bi-heart-pulse text-warning me-1"></i>Phản ứng sau tiêm:</div>
              <div class="text-truncate-2">{{ vac.reactionNotes }}</div>
            </div>
          </div>

          <!-- Card Footer: Nút tích tiêm xong nhanh hoặc tạo lịch hẹn mũi tiếp theo -->
          <div v-if="canEdit" class="p-3 pt-0 bg-theme-card border-0">
            <button 
              v-if="vac.status === 'SCHEDULED'"
              type="button" 
              class="btn btn-success btn-sm w-100 rounded-pill fw-bold d-inline-flex align-items-center justify-content-center py-2 shadow-sm"
              @click="openQuickComplete(vac)"
            >
              <i class="bi bi-check-circle me-1.5"></i> Đã tiêm
            </button>
            <button 
              v-else-if="!hasSubsequentDose(vac)"
              type="button" 
              class="btn btn-outline-primary btn-sm w-100 rounded-pill fw-semibold d-inline-flex align-items-center justify-content-center py-2"
              @click="createNextDoseFrom(vac)"
            >
              <i class="bi bi-calendar-plus me-1.5"></i> + Lên lịch hẹn Mũi {{ (vac.doseNumber || 1) + 1 }}
            </button>
            <div v-else class="text-center extra-small text-theme-muted py-1">
              <i class="bi bi-check-all text-success me-1"></i>Đã có mũi tiếp theo trong sổ
            </div>
          </div>
        </div>
      </div>
    </div>

        <!-- MODAL XÁC NHẬN NHANH ĐÃ TIÊM XONG -->
    <div v-if="showQuickCompleteModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showQuickCompleteModal = false">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 border border-theme animate-modal" style="max-width: 480px;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light">
          <h5 class="mb-0 fw-bold text-theme-main d-flex align-items-center">
            <i class="bi bi-shield-check text-success me-2"></i> Xác nhận đã tiêm
          </h5>
          <button type="button" class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showQuickCompleteModal = false"></button>
        </div>

        <form @submit.prevent="submitQuickComplete" class="p-4">
          <!-- Thông tin vắc-xin -->
          <div class="p-3 rounded-3 bg-success bg-opacity-10 border border-success border-opacity-25 mb-3 text-theme-main">
            <div class="d-flex align-items-center justify-content-between mb-1">
              <span class="badge bg-success text-white rounded-pill extra-small px-2 py-0.5">Mũi thứ {{ quickCompleteItem?.doseNumber || 1 }}</span>
              <span class="extra-small text-theme-muted" v-if="quickCompleteItem?.diseasePrevented">Phòng: {{ quickCompleteItem?.diseasePrevented }}</span>
            </div>
            <h6 class="fw-bold mb-0 text-success fs-5">{{ quickCompleteItem?.vaccineName }}</h6>
          </div>

          <!-- Ngày tiêm thực tế -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">
              Ngày tiêm thực tế <span class="text-danger">*</span>
            </label>
            <SmartDateInput 
              class="form-control bg-theme-light text-theme-main border-theme" 
              v-model="quickCompleteForm.vaccinationDate" 
              required 
            />
            <div class="form-text extra-small text-theme-muted mt-1">
              Mặc định là hôm nay. Bạn có thể chọn ngày khác nếu đã tiêm hôm trước.
            </div>
          </div>

          <!-- Địa điểm tiêm chủng -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Địa điểm tiêm chủng</label>
            <input 
              type="text" 
              class="form-control bg-theme-light text-theme-main border-theme" 
              v-model="quickCompleteForm.location" 
              placeholder="VD: Trung tâm Tiêm chủng VNVC, Trạm Y tế Phường..."
            >
          </div>

          <!-- Số lô vắc-xin (Tùy chọn) -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Số lô vắc-xin (Lot No.) <span class="extra-small text-theme-muted fw-normal">(Tùy chọn)</span></label>
            <input 
              type="text" 
              class="form-control bg-theme-light text-theme-main border-theme" 
              v-model="quickCompleteForm.lotNumber" 
              placeholder="VD: AB12345..."
            >
          </div>

          <!-- Ghi chú / Phản ứng sau tiêm -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Phản ứng sau tiêm / Ghi chú <span class="extra-small text-theme-muted fw-normal">(Tùy chọn)</span></label>
            <textarea 
              class="form-control bg-theme-light text-theme-main border-theme" 
              v-model="quickCompleteForm.reactionNotes" 
              rows="2" 
              placeholder="VD: Bé khỏe mạnh, hơi sốt nhẹ 37.8 độ, vết tiêm bình thường..."
            ></textarea>
          </div>

          <div class="d-flex justify-content-end gap-2 pt-3 border-top border-theme">
            <button type="button" class="btn btn-secondary rounded-pill px-3.5 btn-sm fw-semibold" @click="showQuickCompleteModal = false">
              Hủy bỏ
            </button>
            <button type="submit" class="btn btn-success rounded-pill px-4 btn-sm fw-bold shadow-sm" :disabled="quickCompleting">
              <span v-if="quickCompleting" class="spinner-border spinner-border-sm me-1.5"></span>
              <i v-else class="bi bi-check-circle me-1.5"></i> Đã tiêm
            </button>
          </div>
        </form>
      </div>
    </div>

    <!-- MODAL THÊM / SỬA MŨI TIÊM -->
    <div v-if="showModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showModal = false">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 border border-theme d-flex flex-column animate-modal" style="max-width: 580px; max-height: 88vh;">
        <!-- Header modal cố định -->
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light flex-shrink-0">
          <h5 class="mb-0 fw-bold text-theme-main">
            {{ editingId ? 'Cập nhật mũi tiêm' : (nextDoseContext ? `Lên lịch hẹn Mũi ${form.doseNumber}` : (form.status === 'COMPLETED' ? 'Ghi nhận mũi đã tiêm' : 'Lên lịch hẹn tiêm mới')) }}
          </h5>
          <button type="button" class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showModal = false"></button>
        </div>

        <!-- Thân form cuộn mượt không tràn màn hình -->
        <form @submit.prevent="submitForm" class="d-flex flex-column flex-grow-1 overflow-hidden m-0 p-0">
          <div class="p-4 overflow-y-auto flex-grow-1">
            <div v-if="nextDoseContext" class="alert alert-info border-0 rounded-3 py-2 px-3 small mb-3 d-flex align-items-center gap-2">
              <i class="bi bi-info-circle-fill fs-5 text-primary"></i>
              <div>
                Đang lên lịch hẹn <strong>Mũi {{ form.doseNumber }}</strong> nối tiếp cho <strong>{{ nextDoseContext.vaccineName }}</strong> 
                (Mũi {{ nextDoseContext.prevDose }} đã tiêm ngày {{ formatDate(nextDoseContext.prevDate) }}). Hệ thống sẽ gửi thông báo nhắc bạn trước ngày hẹn này.
              </div>
            </div>

            <!-- Tên loại Vắc-xin & Gợi ý tự động -->
            <div class="mb-3 position-relative" ref="catalogDropdownRef">
              <div class="d-flex justify-content-between align-items-center mb-1">
                <label class="form-label small fw-bold text-theme-main mb-0">Tên loại Vắc-xin <span class="text-danger">*</span></label>
                <button type="button" class="btn btn-link btn-sm text-primary p-0 extra-small text-decoration-none" @click="showGuideModal = true">
                  Xem lịch tiêm chuẩn
                </button>
              </div>

              <div class="input-group">
                <input 
                  type="text" 
                  class="form-control bg-theme-light text-theme-main border-theme" 
                  v-model="form.vaccineName" 
                  placeholder="Nhập tên vắc-xin (VD: 6 trong 1, Viêm gan B, Uốn ván...)" 
                  @focus="showCatalogSuggestions = true"
                  required
                >
                <button 
                  type="button" 
                  class="btn bg-theme-light border-theme border-start-0 text-theme-muted" 
                  @click="showCatalogSuggestions = !showCatalogSuggestions"
                  title="Danh mục vắc-xin gợi ý"
                >
                  <i class="bi" :class="showCatalogSuggestions ? 'bi-chevron-up' : 'bi-chevron-down'"></i>
                </button>
              </div>

              <!-- Dropdown gợi ý các loại vắc xin thông dụng -->
              <div 
                v-if="showCatalogSuggestions && suggestedVaccines.length > 0" 
                class="position-absolute w-100 shadow-lg z-3 mt-1 rounded-3 border border-theme bg-theme-card overflow-hidden"
                style="max-height: 220px; overflow-y: auto;"
              >
                <div class="px-3 py-1.5 bg-theme-light border-bottom border-theme extra-small text-theme-muted fw-bold d-flex justify-content-between align-items-center">
                  <span>Gợi ý vắc-xin thông dụng (Bộ Y tế / VNVC):</span>
                  <button type="button" class="btn btn-link btn-sm p-0 text-decoration-none text-theme-muted" @click="showCatalogSuggestions = false">Đóng</button>
                </div>
                <ul class="list-group list-group-flush mb-0">
                  <li 
                    v-for="item in suggestedVaccines" 
                    :key="item.name" 
                    class="list-group-item list-group-item-action bg-theme-card text-theme-main border-theme py-2 d-flex justify-content-between align-items-center"
                    style="cursor: pointer;"
                    @click="pickCatalogVaccine(item)"
                  >
                    <div>
                      <div class="fw-bold small">{{ item.name }}</div>
                      <div class="extra-small text-theme-muted">{{ item.disease }} ({{ item.targetGroup }})</div>
                    </div>
                    <i class="bi bi-plus text-primary fs-5"></i>
                  </li>
                </ul>
              </div>
            </div>

            <!-- Bệnh phòng ngừa -->
            <div class="mb-3">
              <label class="form-label small fw-bold text-theme-main">Phòng ngừa bệnh gì?</label>
              <input 
                type="text" 
                class="form-control bg-theme-light text-theme-main border-theme" 
                v-model="form.diseasePrevented" 
                placeholder="VD: Bạch hầu, ho gà, uốn ván, bại liệt, Hib, viêm gan B..."
              >
            </div>

            <!-- Trạng thái mũi tiêm (ĐÃ TIÊM PHÒNG vs LÊN LỊCH HẸN) -->
            <div class="mb-3" v-if="!nextDoseContext">
              <label class="form-label small fw-bold text-theme-main d-block mb-1.5">Trạng thái mũi tiêm <span class="text-danger">*</span></label>
              <div class="row g-2">
                <div class="col-6">
                  <div 
                    class="p-2.5 rounded-3 border text-center cursor-pointer transition-all h-100 d-flex flex-column align-items-center justify-content-center"
                    :class="form.status === 'COMPLETED' ? 'border-success bg-success bg-opacity-10 text-success fw-bold shadow-sm' : 'border-theme bg-theme-light text-theme-muted opacity-75'"
                    @click="form.status = 'COMPLETED'"
                    style="cursor: pointer;"
                  >
                    <div class="d-flex align-items-center gap-1.5 mb-1">
                      <i class="bi bi-shield-check fs-5"></i>
                      <span class="small">ĐÃ TIÊM PHÒNG</span>
                    </div>
                    <div class="extra-small opacity-75 fw-normal">Đã chích xong, lưu vào sổ</div>
                  </div>
                </div>
                <div class="col-6">
                  <div 
                    class="p-2.5 rounded-3 border text-center cursor-pointer transition-all h-100 d-flex flex-column align-items-center justify-content-center"
                    :class="form.status === 'SCHEDULED' ? 'border-primary bg-primary bg-opacity-10 text-primary fw-bold shadow-sm' : 'border-theme bg-theme-light text-theme-muted opacity-75'"
                    @click="form.status = 'SCHEDULED'"
                    style="cursor: pointer;"
                  >
                    <div class="d-flex align-items-center gap-1.5 mb-1">
                      <i class="bi bi-calendar-event fs-5"></i>
                      <span class="small">LÊN LỊCH HẸN</span>
                    </div>
                    <div class="extra-small opacity-75 fw-normal">Sắp tới đi chích, để nhắc lịch</div>
                  </div>
                </div>
              </div>
            </div>

            <!-- Mũi thứ mấy -->
            <div class="mb-3">
              <label class="form-label small fw-bold text-theme-main">Mũi thứ mấy? <span class="text-danger">*</span></label>
              <input 
                type="number" 
                class="form-control bg-theme-light text-theme-main border-theme" 
                v-model.number="form.doseNumber" 
                min="1" 
                required
              >
            </div>

            <!-- Ngày tiêm thực tế HOẶC Ngày hẹn đi tiêm -->
            <div class="mb-3">
              <div class="d-flex justify-content-between align-items-center mb-1">
                <label class="form-label small fw-bold text-theme-main mb-0">
                  {{ form.status === 'COMPLETED' ? 'Ngày tiêm thực tế' : 'Ngày hẹn đi tiêm' }} <span class="text-danger">*</span>
                </label>
                <!-- Đếm ngược ngày hẹn hiển thị trực tiếp khi chọn ngày -->
                <span 
                  v-if="form.status === 'SCHEDULED' && form.vaccinationDate" 
                  class="badge extra-small px-2.5 py-0.5 rounded-pill fw-semibold"
                  :class="getRemainingBadgeClass(form.vaccinationDate)"
                >
                  <i class="bi bi-hourglass-split me-1"></i>{{ getRemainingDaysText(form.vaccinationDate) }}
                </span>
              </div>
              <SmartDateInput 
                class="form-control bg-theme-light text-theme-main border-theme" 
                v-model="form.vaccinationDate" 
                required 
              />
              <div class="form-text extra-small text-theme-muted mt-1">
                {{ form.status === 'COMPLETED' ? 'Lưu thông tin ngày bạn đã tiêm mũi này vào hồ sơ y tế.' : 'Lịch hẹn sẽ tự động nhắc nhở qua Telegram và đồng bộ lên Lịch tổng quan Dashboard.' }}
              </div>
            </div>

            <!-- Địa điểm tiêm -->
            <div class="mb-3">
              <label class="form-label small fw-bold text-theme-main">Địa điểm tiêm chủng</label>
              <input 
                type="text" 
                class="form-control bg-theme-light text-theme-main border-theme" 
                v-model="form.location" 
                placeholder="VD: Trung tâm Tiêm chủng VNVC, Trạm Y tế Phường, BV Nhi Đồng..."
              >
            </div>

            <!-- Chỉ khi ĐÃ TIÊM HOÀN THÀNH mới có Số lô, NSX & Phản ứng sau tiêm -->
            <div v-if="form.status === 'COMPLETED'">
              <!-- Số lô vắc-xin & Hãng sản xuất -->
              <div class="row g-3 mb-3">
                <div class="col-12 col-md-6">
                  <label class="form-label small fw-bold text-theme-main">Số lô vắc-xin (Lot No.) <span class="extra-small text-theme-muted fw-normal">(Tùy chọn)</span></label>
                  <input 
                    type="text" 
                    class="form-control bg-theme-light text-theme-main border-theme" 
                    v-model="form.lotNumber" 
                    placeholder="VD: AB12345, VN-987..."
                  >
                </div>
                <div class="col-12 col-md-6">
                  <label class="form-label small fw-bold text-theme-main">Hãng sản xuất / Quốc gia <span class="extra-small text-theme-muted fw-normal">(Tùy chọn)</span></label>
                  <input 
                    type="text" 
                    class="form-control bg-theme-light text-theme-main border-theme" 
                    v-model="form.manufacturer" 
                    placeholder="VD: Sanofi Pasteur (Pháp), Pfizer (Mỹ)..."
                  >
                </div>
              </div>

              <!-- Phản ứng sau tiêm -->
              <div class="mb-2">
                <label class="form-label small fw-bold text-theme-main">Phản ứng sau tiêm & Ghi chú y tế <span class="extra-small text-theme-muted fw-normal">(Tùy chọn)</span></label>
                <textarea 
                  class="form-control bg-theme-light text-theme-main border-theme" 
                  v-model="form.reactionNotes" 
                  rows="2" 
                  placeholder="VD: Sốt nhẹ 38 độ trong 24h đầu, sưng nhẹ chỗ tiêm, không dị ứng..."
                ></textarea>
              </div>
            </div>

            <div v-else class="mb-2">
              <label class="form-label small fw-bold text-theme-main">Ghi chú nhắc hẹn (nếu có)</label>
              <textarea 
                class="form-control bg-theme-light text-theme-main border-theme" 
                v-model="form.reactionNotes" 
                rows="2" 
                placeholder="VD: Cần mang theo sổ tiêm chủng, chuẩn bị thuốc hạ sốt dự phòng..."
              ></textarea>
            </div>
          </div>

          <!-- Footer cố định của Modal -->
          <div class="p-3 border-top border-theme d-flex justify-content-end gap-2 bg-theme-light flex-shrink-0">
            <button type="button" class="btn btn-secondary rounded-pill px-3.5 btn-sm fw-semibold" @click="showModal = false">Hủy bỏ</button>
            <button type="submit" class="btn btn-primary rounded-pill px-4 btn-sm fw-bold shadow-sm" :disabled="submitting">
              <span v-if="submitting" class="spinner-border spinner-border-sm me-1.5"></span>
              {{ editingId ? 'Cập nhật mũi tiêm' : (nextDoseContext ? `Lưu lịch hẹn Mũi ${form.doseNumber}` : (form.status === 'COMPLETED' ? 'Lưu vào sổ tiêm' : 'Lưu lịch hẹn')) }}
            </button>
          </div>
        </form>
      </div>
    </div>

    <!-- MODAL HƯỚNG DẪN LỊCH TIÊM CHỦNG CHUẨN BỘ Y TẾ -->
    <div v-if="showGuideModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showGuideModal = false">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 overflow-hidden border border-theme animate-modal" style="max-width: 680px; max-height: 85vh; display: flex; flex-direction: column;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light flex-shrink-0">
          <h5 class="mb-0 fw-bold text-theme-main d-flex align-items-center">
            <i class="bi bi-journal-medical text-success me-2"></i>Lịch tiêm chủng chuẩn (Bộ Y tế & VNVC)
          </h5>
          <button class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showGuideModal = false"></button>
        </div>

        <div class="p-3 overflow-auto flex-grow-1 bg-theme-card">
          <p class="small text-theme-muted mb-3">
            Bấm <strong>[+ Ghi nhận mũi này]</strong> để hệ thống tự động điền tên vắc-xin, bệnh phòng ngừa và phác đồ gợi ý vào sổ tiêm chủng của bạn.
          </p>

          <div class="d-flex flex-column gap-3">
            <div v-for="(group, idx) in immunizationGuidelines" :key="idx" class="border border-theme rounded-3 p-3 bg-theme-light">
              <div class="d-flex align-items-center justify-content-between mb-2">
                <h6 class="fw-bold text-primary mb-0"><i class="bi bi-shield-check me-1.5"></i>{{ group.age }}</h6>
                <span class="badge bg-primary bg-opacity-10 text-primary extra-small">{{ group.items.length }} loại vắc-xin</span>
              </div>

              <div class="list-group list-group-flush bg-transparent">
                <div 
                  v-for="(vac, vIdx) in group.items" 
                  :key="vIdx" 
                  class="list-group-item bg-transparent px-0 py-2 border-theme d-flex justify-content-between align-items-center flex-wrap gap-2"
                >
                  <div>
                    <div class="fw-bold small text-theme-main">{{ vac.name }}</div>
                    <div class="extra-small text-theme-muted">
                      <span class="text-success fw-semibold">Phòng ngừa:</span> {{ vac.disease }} | 
                      <span class="text-primary fw-semibold">Phác đồ:</span> {{ vac.schedule }}
                    </div>
                  </div>

                  <button 
                    v-if="canEdit" 
                    type="button" 
                    class="btn btn-sm btn-outline-primary rounded-pill extra-small px-3 py-1 fw-semibold flex-shrink-0"
                    @click="applyGuideToForm(vac)"
                  >
                    + Ghi nhận mũi này
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div class="p-3 border-top border-theme bg-theme-light text-end flex-shrink-0">
          <button type="button" class="btn btn-secondary rounded-pill px-4 btn-sm fw-semibold" @click="showGuideModal = false">
            Đóng
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted, computed } from 'vue';
import axios from 'axios';
import { toast } from '@/utils/toast';
import SmartDateInput from '@/components/common/SmartDateInput.vue';

const vaccinations = ref([]);
const profiles = ref([]);
const selectedProfileId = ref(null);
const canEdit = ref(false);
const loading = ref(true);
const showModal = ref(false);
const showGuideModal = ref(false);
const showCatalogSuggestions = ref(false);
const submitting = ref(false);
const editingId = ref(null);
const searchQuery = ref('');
const filterTab = ref('ALL');
const catalogDropdownRef = ref(null);

// Modal Xác nhận nhanh đã tiêm xong
const showQuickCompleteModal = ref(false);
const quickCompleting = ref(false);
const quickCompleteItem = ref(null);
const quickCompleteForm = reactive({
  vaccinationDate: '',
  location: '',
  lotNumber: '',
  reactionNotes: ''
});

// Ngày hôm nay theo giờ máy người dùng (toISOString() trả về ngày UTC, trước 7h sáng giờ VN sẽ bị lùi 1 ngày)
const localToday = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const nextDoseContext = ref(null);

const isDarkMode = computed(() => document.documentElement.getAttribute('data-bs-theme') === 'dark');

// Danh mục vắc-xin thông dụng chuẩn Bộ Y tế & VNVC
const commonVaccines = [
  {
    name: 'Vắc-xin Viêm gan B (Engerix B / Gene-HBvax)',
    disease: 'Viêm gan B, phòng ung thư gan',
    targetGroup: 'Sơ sinh & Người lớn',
    recommendedDoses: 3,
    intervals: [
      { dose: 1, nextMonths: 1, desc: 'Mũi 2 sau 1 tháng' },
      { dose: 2, nextMonths: 5, desc: 'Mũi 3 sau 5-6 tháng' },
      { dose: 3, nextMonths: 60, desc: 'Tiêm nhắc lại sau 5 năm' }
    ]
  },
  {
    name: 'Vắc-xin Lao (BCG)',
    disease: 'Bệnh lao phổi, lao màng não',
    targetGroup: 'Trẻ sơ sinh trong 30 ngày đầu',
    recommendedDoses: 1,
    intervals: []
  },
  {
    name: 'Vắc-xin 6 trong 1 (Hexaxim / Infanrix Hexa)',
    disease: 'Bạch hầu, Ho gà, Uốn ván, Bại liệt, Hib, Viêm gan B',
    targetGroup: 'Trẻ 2, 3, 4 tháng và 16-18 tháng',
    recommendedDoses: 4,
    intervals: [
      { dose: 1, nextMonths: 1, desc: 'Mũi 2 sau 1 tháng' },
      { dose: 2, nextMonths: 1, desc: 'Mũi 3 sau 1 tháng' },
      { dose: 3, nextMonths: 12, desc: 'Mũi 4 nhắc lại sau 1 năm' }
    ]
  },
  {
    name: 'Vắc-xin Phế cầu khuẩn (Synflorix / Prevenar 13)',
    disease: 'Viêm phổi, Viêm màng não, Viêm tai giữa do phế cầu',
    targetGroup: 'Trẻ từ 2 tháng & Người lớn, người già',
    recommendedDoses: 4,
    intervals: [
      { dose: 1, nextMonths: 1, desc: 'Mũi 2 sau 1 tháng' },
      { dose: 2, nextMonths: 1, desc: 'Mũi 3 sau 1 tháng' },
      { dose: 3, nextMonths: 6, desc: 'Mũi nhắc lại sau 6-12 tháng' }
    ]
  },
  {
    name: 'Vắc-xin Rotavirus (Rotarix / Rotateq)',
    disease: 'Tiêu chảy cấp do Rotavirus',
    targetGroup: 'Trẻ từ 6 tuần đến 8 tháng tuổi',
    recommendedDoses: 3,
    intervals: [
      { dose: 1, nextMonths: 1, desc: 'Liều 2 sau 1 tháng' },
      { dose: 2, nextMonths: 1, desc: 'Liều 3 sau 1 tháng' }
    ]
  },
  {
    name: 'Vắc-xin Cúm mùa (Vaxigrip Tetra / Influvac Tetra)',
    disease: 'Cúm mùa (chủng cúm A, B)',
    targetGroup: 'Trẻ từ 6 tháng & Người lớn, phụ nữ mang thai',
    recommendedDoses: 1,
    intervals: [
      { dose: 1, nextMonths: 12, desc: 'Tiêm nhắc lại hàng năm' }
    ]
  },
  {
    name: 'Vắc-xin Sởi - Quai bị - Rubella (MMR II / Priorix)',
    disease: 'Sởi, Quai bị, Rubella',
    targetGroup: 'Trẻ từ 9-12 tháng & Phụ nữ trước mang thai',
    recommendedDoses: 2,
    intervals: [
      { dose: 1, nextMonths: 3, desc: 'Mũi 2 sau 3 tháng hoặc lúc 4-6 tuổi' }
    ]
  },
  {
    name: 'Vắc-xin Thủy đậu (Varivax / Varicella)',
    disease: 'Bệnh thủy đậu (trái rạ)',
    targetGroup: 'Trẻ từ 9 tháng & Người lớn chưa mắc',
    recommendedDoses: 2,
    intervals: [
      { dose: 1, nextMonths: 3, desc: 'Mũi 2 sau 3 tháng' }
    ]
  },
  {
    name: 'Vắc-xin Viêm não Nhật Bản (Imojev / Jevax)',
    disease: 'Bệnh viêm não Nhật Bản',
    targetGroup: 'Trẻ từ 9 tháng tuổi & Người lớn',
    recommendedDoses: 2,
    intervals: [
      { dose: 1, nextMonths: 12, desc: 'Mũi 2 nhắc lại sau 1 năm' }
    ]
  },
  {
    name: 'Vắc-xin HPV (Gardasil 9 / Gardasil 4)',
    disease: 'Ung thư cổ tử cung, u nhú sinh dục, sùi mào gà do HPV',
    targetGroup: 'Nam & Nữ từ 9 đến 45 tuổi',
    recommendedDoses: 3,
    intervals: [
      { dose: 1, nextMonths: 2, desc: 'Mũi 2 sau 2 tháng' },
      { dose: 2, nextMonths: 4, desc: 'Mũi 3 sau 4 tháng (sau mũi 1 là 6 tháng)' }
    ]
  },
  {
    name: 'Vắc-xin Uốn ván (VAT / Tetanus)',
    disease: 'Bệnh uốn ván',
    targetGroup: 'Phụ nữ mang thai, Người bị thương tích',
    recommendedDoses: 2,
    intervals: [
      { dose: 1, nextMonths: 1, desc: 'Mũi 2 sau 1 tháng' },
      { dose: 2, nextMonths: 6, desc: 'Mũi 3 sau 6 tháng' }
    ]
  },
  {
    name: 'Vắc-xin Dại (Verorab / Abhayrab)',
    disease: 'Bệnh dại do động vật cắn/cào',
    targetGroup: 'Người bị chó/mèo cắn hoặc tiêm dự phòng',
    recommendedDoses: 5,
    intervals: [
      { dose: 1, nextMonths: 0, nextDays: 3, desc: 'Mũi 2 ngày thứ 3' },
      { dose: 2, nextMonths: 0, nextDays: 4, desc: 'Mũi 3 ngày thứ 7' },
      { dose: 3, nextMonths: 0, nextDays: 7, desc: 'Mũi 4 ngày thứ 14' }
    ]
  }
];

// Lịch tiêm khuyến nghị Bộ Y tế theo các mốc tuổi
const immunizationGuidelines = [
  {
    age: 'Sơ sinh (0 - 30 ngày tuổi)',
    items: [
      { name: 'Vắc-xin Lao (BCG)', disease: 'Bệnh lao', schedule: 'Tiêm 1 mũi duy nhất trong tháng đầu sau sinh' },
      { name: 'Vắc-xin Viêm gan B sơ sinh', disease: 'Viêm gan B', schedule: 'Tiêm trong vòng 24 giờ đầu sau sinh' }
    ]
  },
  {
    age: 'Trẻ 2 - 4 tháng tuổi',
    items: [
      { name: 'Vắc-xin 6 trong 1 (Hexaxim / Infanrix)', disease: 'Bạch hầu, ho gà, uốn ván, bại liệt, Hib, viêm gan B', schedule: '3 mũi lúc 2, 3, 4 tháng tuổi (mỗi mũi cách nhau 1 tháng)' },
      { name: 'Vắc-xin Phế cầu (Synflorix / Prevenar 13)', disease: 'Viêm phổi, viêm màng não do phế cầu', schedule: '3 mũi lúc 2, 3, 4 tháng tuổi + 1 mũi nhắc lại lúc 11-15 tháng' },
      { name: 'Vắc-xin ngừa Tiêu chảy Rota (Rotarix)', disease: 'Tiêu chảy cấp do Rotavirus', schedule: 'Uống 2 liều (Rotarix) hoặc 3 liều (Rotateq) trước 6-8 tháng tuổi' }
    ]
  },
  {
    age: 'Trẻ 6 - 12 tháng tuổi',
    items: [
      { name: 'Vắc-xin Cúm mùa', disease: 'Cúm A, B', schedule: 'Tiêm 2 mũi cách nhau 1 tháng cho trẻ dưới 9 tuổi tiêm lần đầu; sau đó tiêm nhắc hàng năm' },
      { name: 'Vắc-xin Sởi đơn / Sởi - Quai bị - Rubella', disease: 'Sởi, Quai bị, Rubella', schedule: 'Mũi 1 lúc 9-12 tháng tuổi, mũi 2 nhắc lại sau 3 tháng hoặc lúc 4-6 tuổi' },
      { name: 'Vắc-xin Viêm não Nhật Bản (Imojev)', disease: 'Viêm não Nhật Bản', schedule: 'Mũi 1 lúc 9 tháng tuổi, mũi 2 nhắc lại sau 1-2 năm' }
    ]
  },
  {
    age: 'Trẻ 1 - 2 tuổi',
    items: [
      { name: 'Vắc-xin Thủy đậu (Varivax)', disease: 'Bệnh thủy đậu (trái rạ)', schedule: 'Mũi 1 từ 9-12 tháng, mũi 2 cách mũi 1 ít nhất 3 tháng' },
      { name: 'Vắc-xin Viêm gan A (Avaxim)', disease: 'Bệnh viêm gan A', schedule: 'Tiêm 2 mũi cách nhau 6 - 12 tháng' },
      { name: 'Mũi nhắc 6 trong 1 (Mũi 4)', disease: 'Bạch hầu, ho gà, uốn ván...', schedule: 'Tiêm nhắc lại lúc 16 - 18 tháng tuổi' }
    ]
  },
  {
    age: 'Thanh thiếu niên & Người trưởng thành (9 - 45 tuổi)',
    items: [
      { name: 'Vắc-xin HPV (Gardasil 9)', disease: 'Ung thư cổ tử cung, u nhú sinh dục', schedule: 'Phác đồ 2-3 mũi cho cả nam và nữ từ 9 đến 45 tuổi' },
      { name: 'Vắc-xin Uốn ván nhắc lại (Td / VAT)', disease: 'Uốn ván, bạch hầu', schedule: 'Tiêm nhắc lại mỗi 5 - 10 năm một lần' },
      { name: 'Vắc-xin Viêm gan B (Người lớn)', disease: 'Viêm gan B', schedule: 'Kiểm tra kháng thể Anti-HBs và tiêm phác đồ 3 mũi nếu kháng thể < 10 mIU/mL' }
    ]
  }
];

const form = reactive({
  vaccineName: '',
  diseasePrevented: '',
  doseNumber: 1,
  status: 'SCHEDULED',
  vaccinationDate: localToday(),
  nextDoseDate: '',
  location: '',
  lotNumber: '',
  manufacturer: '',
  reactionNotes: ''
});

// Lọc danh mục gợi ý vắc xin theo từ khóa đang gõ
const suggestedVaccines = computed(() => {
  if (!form.vaccineName.trim()) return commonVaccines;
  const q = form.vaccineName.toLowerCase().trim();
  return commonVaccines.filter(v => 
    v.name.toLowerCase().includes(q) || 
    v.disease.toLowerCase().includes(q) || 
    v.targetGroup.toLowerCase().includes(q)
  );
});

// Thống kê
const completedCount = computed(() => {
  return vaccinations.value.filter(v => v.status === 'COMPLETED').length;
});

const upcomingCount = computed(() => {
  const today = localToday();
  return vaccinations.value.filter(v => {
    // 1. Mũi hẹn chưa tiêm và chưa quá hạn
    if (v.status === 'SCHEDULED' && (!v.vaccinationDate || v.vaccinationDate >= today)) return true;
    // 2. Mũi đã tiêm nhưng có hẹn mũi tiếp theo trong tương lai
    if (v.status === 'COMPLETED' && v.nextDoseDate && v.nextDoseDate >= today && !hasSubsequentDose(v)) return true;
    return false;
  }).length;
});

const hasSubsequentDose = (vac) => {
  return vaccinations.value.some(other => 
    (other.vaccineName || '').trim().toLowerCase() === (vac.vaccineName || '').trim().toLowerCase() && 
    (other.doseNumber || 1) > (vac.doseNumber || 1)
  );
};

const overdueCount = computed(() => {
  const today = localToday();
  return vaccinations.value.filter(v => {
    // 1. Mũi hẹn lịch nhưng ngày hẹn đã qua mà chưa tiêm
    if (v.status === 'SCHEDULED' && v.vaccinationDate && v.vaccinationDate < today) return true;
    // 2. Mũi đã tiêm nhưng ngày hẹn mũi kế tiếp đã qua mà chưa có mũi tiếp theo
    if (v.status === 'COMPLETED' && v.nextDoseDate && v.nextDoseDate < today) {
      return !hasSubsequentDose(v);
    }
    return false;
  }).length;
});

// Lọc danh sách hiển thị theo Tab & Từ khóa tìm kiếm
const filteredVaccinations = computed(() => {
  let list = vaccinations.value;
  const today = localToday();

  if (filterTab.value === 'COMPLETED') {
    list = list.filter(v => v.status === 'COMPLETED');
  } else if (filterTab.value === 'UPCOMING') {
    list = list.filter(v => {
      if (v.status === 'SCHEDULED' && (!v.vaccinationDate || v.vaccinationDate >= today)) return true;
      if (v.status === 'COMPLETED' && v.nextDoseDate && v.nextDoseDate >= today && !hasSubsequentDose(v)) return true;
      return false;
    });
  } else if (filterTab.value === 'OVERDUE') {
    list = list.filter(v => {
      if (v.status === 'SCHEDULED' && v.vaccinationDate && v.vaccinationDate < today) return true;
      if (v.status === 'COMPLETED' && v.nextDoseDate && v.nextDoseDate < today) {
        return !hasSubsequentDose(v);
      }
      return false;
    });
  }

  if (searchQuery.value.trim()) {
    const q = searchQuery.value.toLowerCase().trim();
    list = list.filter(v => 
      (v.vaccineName && v.vaccineName.toLowerCase().includes(q)) ||
      (v.diseasePrevented && v.diseasePrevented.toLowerCase().includes(q)) ||
      (v.location && v.location.toLowerCase().includes(q)) ||
      (v.lotNumber && v.lotNumber.toLowerCase().includes(q)) ||
      (v.manufacturer && v.manufacturer.toLowerCase().includes(q))
    );
  }

  return list;
});

// Trợ giúp ngày tháng & trạng thái
const formatDate = (dateStr) => {
  if (!dateStr) return '---';
  try {
    const d = new Date(dateStr);
    if (Number.isNaN(d.getTime())) return dateStr;
    return d.toLocaleDateString('vi-VN');
  } catch {
    return dateStr;
  }
};

const getStatusText = (vac) => {
  const today = localToday();
  if (vac.status === 'SCHEDULED') {
    if (vac.vaccinationDate && vac.vaccinationDate < today) {
      return 'Quá hạn hẹn tiêm';
    }
    return 'Đã hẹn lịch';
  }
  if (vac.nextDoseDate && vac.nextDoseDate < today) {
    if (!hasSubsequentDose(vac)) return 'Quá hạn mũi kế';
  }
  return 'Đã tiêm';
};

const getStatusBadgeClass = (vac) => {
  const text = getStatusText(vac);
  if (text === 'Đã tiêm') return 'bg-success bg-opacity-10 text-success border border-success border-opacity-25';
  if (text === 'Đã hẹn lịch') return 'bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25';
  return 'bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25';
};

const getCardIconBg = (vac) => {
  const text = getStatusText(vac);
  if (text === 'Đã tiêm') return 'bg-success bg-opacity-10 text-success';
  if (text === 'Đã hẹn lịch') return 'bg-primary bg-opacity-10 text-primary';
  return 'bg-danger bg-opacity-10 text-danger';
};

const getRemainingDaysText = (dateStr) => {
  if (!dateStr) return '';
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const target = new Date(dateStr);
  target.setHours(0, 0, 0, 0);
  const diffTime = target.getTime() - today.getTime();
  const diffDays = Math.round(diffTime / (1000 * 60 * 60 * 24));

  if (diffDays === 0) return 'Hôm nay';
  if (diffDays === 1) return 'Ngày mai';
  if (diffDays > 1) return `Còn ${diffDays} ngày nữa`;
  if (diffDays === -1) return 'Trễ 1 ngày';
  return `Trễ ${Math.abs(diffDays)} ngày`;
};

const getRemainingBadgeClass = (dateStr) => {
  if (!dateStr) return 'bg-secondary text-white';
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const target = new Date(dateStr);
  target.setHours(0, 0, 0, 0);
  const diffTime = target.getTime() - today.getTime();
  const diffDays = Math.round(diffTime / (1000 * 60 * 60 * 24));

  if (diffDays < 0) return 'bg-danger text-white';
  if (diffDays === 0 || diffDays === 1) return 'bg-warning text-dark fw-bold';
  return 'bg-primary text-white';
};

const getScheduledBoxClass = (dateStr) => {
  if (!dateStr) return 'bg-theme-light border-theme';
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const target = new Date(dateStr);
  target.setHours(0, 0, 0, 0);
  const diffTime = target.getTime() - today.getTime();
  const diffDays = Math.round(diffTime / (1000 * 60 * 60 * 24));

  if (diffDays < 0) return 'bg-danger bg-opacity-10 border-danger border-opacity-25 text-danger';
  if (diffDays === 0 || diffDays === 1) return 'bg-warning bg-opacity-10 border-warning border-opacity-25 text-warning-emphasis';
  return 'bg-primary bg-opacity-10 border-primary border-opacity-25 text-primary';
};

const getNextDoseBoxClass = (vac) => {
  const today = localToday();
  if (vac.nextDoseDate < today) {
    return 'bg-danger bg-opacity-10 border-danger border-opacity-25 text-danger';
  }
  return 'bg-primary bg-opacity-10 border-primary border-opacity-25 text-primary';
};

const getNextDoseBadgeClass = (vac) => {
  return getRemainingBadgeClass(vac.nextDoseDate);
};

const getNextDoseRemainingText = getRemainingDaysText;

// API Fetch
const fetchVaccinations = async () => {
  loading.value = true;
  try {
    const url = selectedProfileId.value ? `/api/vaccinations?profileId=${selectedProfileId.value}` : '/api/vaccinations';
    const res = await axios.get(url);
    vaccinations.value = res.data.vaccinations || [];
    profiles.value = res.data.profiles || [];
    selectedProfileId.value = res.data.currentProfileId;
    canEdit.value = res.data.canEdit;
  } catch (err) {
    console.error("Lỗi tải lịch tiêm chủng", err);
    toast.error("Không thể tải dữ liệu tiêm chủng. Vui lòng kiểm tra lại kết nối.");
  } finally {
    loading.value = false;
  }
};

// Modal Actions
const openCreateModal = () => {
  editingId.value = null;
  nextDoseContext.value = null;
  form.vaccineName = '';
  form.diseasePrevented = '';
  form.doseNumber = 1;
  // Mặc định là COMPLETED ("Đã tiêm phòng") để người dùng nhập mũi đã tiêm; nếu đang ở tab UPCOMING thì chọn SCHEDULED
  form.status = filterTab.value === 'UPCOMING' ? 'SCHEDULED' : 'COMPLETED';
  form.vaccinationDate = localToday();
  form.nextDoseDate = '';
  form.location = '';
  form.lotNumber = '';
  form.manufacturer = '';
  form.reactionNotes = '';
  showCatalogSuggestions.value = false;
  showModal.value = true;
};

const editVaccination = (vac) => {
  editingId.value = vac.id;
  nextDoseContext.value = null;
  form.vaccineName = vac.vaccineName || '';
  form.diseasePrevented = vac.diseasePrevented || '';
  form.doseNumber = vac.doseNumber || 1;
  form.status = vac.status || 'COMPLETED';
  form.vaccinationDate = vac.vaccinationDate || localToday();
  form.nextDoseDate = vac.nextDoseDate || '';
  form.location = vac.location || '';
  form.lotNumber = vac.lotNumber || '';
  form.manufacturer = vac.manufacturer || '';
  form.reactionNotes = vac.reactionNotes || '';
  showCatalogSuggestions.value = false;
  showModal.value = true;
};

// Tạo lịch hẹn mũi tiếp theo (One-click từ thẻ mũi tiêm trước)
const createNextDoseFrom = (vac) => {
  editingId.value = null;
  const nextDoseNum = (vac.doseNumber || 1) + 1;
  nextDoseContext.value = {
    prevDose: vac.doseNumber || 1,
    prevDate: vac.vaccinationDate,
    vaccineName: vac.vaccineName
  };

  form.vaccineName = vac.vaccineName || '';
  form.diseasePrevented = vac.diseasePrevented || '';
  form.doseNumber = nextDoseNum;
  
  // Mũi tiếp theo mặc định là "Lên lịch hẹn" (SCHEDULED)
  form.status = 'SCHEDULED';

  const today = localToday();
  let suggestedDate = vac.nextDoseDate || '';

  if (!suggestedDate && vac.vaccinationDate) {
    const matched = commonVaccines.find(v => v.name.toLowerCase() === (vac.vaccineName || '').toLowerCase());
    const interval = matched?.intervals?.find(i => i.dose === (vac.doseNumber || 1));
    if (interval) {
      const base = new Date(vac.vaccinationDate);
      if (!Number.isNaN(base.getTime())) {
        if (interval.nextMonths) base.setMonth(base.getMonth() + interval.nextMonths);
        if (interval.nextDays) base.setDate(base.getDate() + interval.nextDays);
        suggestedDate = base.toISOString().split('T')[0];
      }
    }
  }

  // Ngày hẹn đã trôi qua mà chưa tiêm → phải hẹn lại từ hôm nay
  if (suggestedDate && suggestedDate < today) suggestedDate = today;
  if (!suggestedDate) suggestedDate = today;

  form.vaccinationDate = suggestedDate;
  form.nextDoseDate = '';
  form.location = vac.location || '';
  form.lotNumber = '';
  form.manufacturer = vac.manufacturer || '';
  form.reactionNotes = '';
  showCatalogSuggestions.value = false;
  showModal.value = true;

  if (suggestedDate) {
    toast.info(`Đã gợi ý ngày hẹn Mũi ${nextDoseNum}: ${formatDate(suggestedDate)}`);
  }
};

// Chọn vắc xin từ danh mục gợi ý
const pickCatalogVaccine = (item) => {
  form.vaccineName = item.name;
  form.diseasePrevented = item.disease;
  showCatalogSuggestions.value = false;
};

const applyGuideToForm = (guideItem) => {
  showGuideModal.value = false;
  openCreateModal();
  form.vaccineName = guideItem.name;
  form.diseasePrevented = guideItem.disease;
};

const handleGlobalClick = (e) => {
  if (catalogDropdownRef.value && !catalogDropdownRef.value.contains(e.target)) {
    showCatalogSuggestions.value = false;
  }
};

const openQuickComplete = (vac) => {
  quickCompleteItem.value = vac;
  const today = localToday();
  quickCompleteForm.vaccinationDate = (vac.vaccinationDate && vac.vaccinationDate <= today) 
    ? vac.vaccinationDate 
    : today;
  quickCompleteForm.location = vac.location || '';
  quickCompleteForm.lotNumber = vac.lotNumber || '';
  quickCompleteForm.reactionNotes = vac.reactionNotes || '';
  showQuickCompleteModal.value = true;
};

const submitQuickComplete = async () => {
  if (!quickCompleteItem.value) return;
  const today = localToday();
  if (!quickCompleteForm.vaccinationDate) {
    toast.error('Vui lòng chọn ngày tiêm thực tế.');
    return;
  }
  if (quickCompleteForm.vaccinationDate > today) {
    toast.error('Ngày tiêm thực tế không thể ở tương lai. Nếu chưa tiêm, vui lòng giữ lịch hẹn.');
    return;
  }

  const dose = quickCompleteItem.value.doseNumber || 1;
  const name = (quickCompleteItem.value.vaccineName || '').trim().toLowerCase();
  const sameVaccine = vaccinations.value.filter(v =>
    v.id !== quickCompleteItem.value.id && (v.vaccineName || '').trim().toLowerCase() === name
  );
  const prev = sameVaccine.find(v => (v.doseNumber || 1) < dose && v.vaccinationDate && v.vaccinationDate >= quickCompleteForm.vaccinationDate);
  if (prev) {
    toast.error(`Ngày tiêm của Mũi ${dose} phải sau ngày Mũi ${prev.doseNumber || 1} (${formatDate(prev.vaccinationDate)}).`);
    return;
  }
  const next = sameVaccine.find(v => (v.doseNumber || 1) > dose && v.vaccinationDate && v.vaccinationDate <= quickCompleteForm.vaccinationDate);
  if (next) {
    toast.error(`Ngày tiêm của Mũi ${dose} phải trước ngày Mũi ${next.doseNumber || 1} (${formatDate(next.vaccinationDate)}).`);
    return;
  }

  quickCompleting.value = true;
  try {
    const payload = {
      id: quickCompleteItem.value.id,
      profileId: selectedProfileId.value,
      vaccineName: quickCompleteItem.value.vaccineName,
      diseasePrevented: quickCompleteItem.value.diseasePrevented,
      doseNumber: dose,
      status: 'COMPLETED',
      vaccinationDate: quickCompleteForm.vaccinationDate,
      nextDoseDate: null,
      location: quickCompleteForm.location,
      lotNumber: quickCompleteForm.lotNumber,
      manufacturer: quickCompleteItem.value.manufacturer || '',
      reactionNotes: quickCompleteForm.reactionNotes
    };

    const res = await axios.post('/api/vaccinations', payload);
    if (res.data.success) {
      toast.success(`Đã cập nhật Mũi ${dose}: Đã tiêm!`);
      showQuickCompleteModal.value = false;
      fetchVaccinations();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  } finally {
    quickCompleting.value = false;
  }
};

// Ràng buộc nghiệp vụ trước khi lưu
const validateDose = () => {
  const today = localToday();
  const date = form.vaccinationDate;
  const dose = form.doseNumber || 1;
  const name = form.vaccineName.trim().toLowerCase();
  if (!date) return 'Vui lòng chọn ngày.';

  if (form.status === 'COMPLETED') {
    if (date > today) return 'Ngày tiêm thực tế không thể ở tương lai. Nếu chưa tiêm, hãy chọn "Lên lịch hẹn".';
  } else if (date < today) {
    const original = vaccinations.value.find(v => v.id === editingId.value);
    if (!original || original.vaccinationDate !== date) {
      return 'Ngày hẹn tiêm phải từ hôm nay trở đi. Nếu đã tiêm rồi, hãy chọn "Đã tiêm phòng".';
    }
  }

  const sameVaccine = vaccinations.value.filter(v =>
    v.id !== editingId.value && (v.vaccineName || '').trim().toLowerCase() === name
  );
  if (sameVaccine.some(v => (v.doseNumber || 1) === dose)) {
    return `Mũi ${dose} của vắc-xin này đã có trong sổ tiêm.`;
  }
  const prev = sameVaccine.find(v => (v.doseNumber || 1) < dose && v.vaccinationDate && v.vaccinationDate >= date);
  if (prev) return `Ngày của Mũi ${dose} phải sau ngày Mũi ${prev.doseNumber || 1} (${formatDate(prev.vaccinationDate)}).`;
  const next = sameVaccine.find(v => (v.doseNumber || 1) > dose && v.vaccinationDate && v.vaccinationDate <= date);
  if (next) return `Ngày của Mũi ${dose} phải trước ngày Mũi ${next.doseNumber || 1} (${formatDate(next.vaccinationDate)}).`;
  return null;
};

const submitForm = async () => {
  if (!form.vaccineName.trim()) {
    toast.error("Vui lòng nhập tên loại vắc-xin!");
    return;
  }
  const error = validateDose();
  if (error) {
    toast.error(error);
    return;
  }
  submitting.value = true;
  try {
    const payload = {
      ...form,
      id: editingId.value,
      profileId: selectedProfileId.value,
      nextDoseDate: (editingId.value && form.nextDoseDate) ? form.nextDoseDate : null
    };
    const res = await axios.post('/api/vaccinations', payload);
    if (res.data.success) {
      toast.success(res.data.message || 'Lưu thông tin tiêm chủng thành công.');
      showModal.value = false;
      fetchVaccinations();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  } finally {
    submitting.value = false;
  }
};

const deleteVaccination = async (id) => {
  if (!await toast.confirm("Xác nhận xóa", "Bạn có chắc chắn muốn xóa mũi tiêm này khỏi sổ tiêm chủng?")) return;
  try {
    const res = await axios.delete(`/api/vaccinations/${id}`);
    if (res.data.success) {
      toast.success("Đã xóa mũi tiêm thành công.");
      fetchVaccinations();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  }
};

onMounted(() => {
  fetchVaccinations();
  document.addEventListener('pointerdown', handleGlobalClick);
});

onUnmounted(() => {
  document.removeEventListener('pointerdown', handleGlobalClick);
});
</script>

<style scoped>
.hover-lift { 
  transition: transform 0.2s ease, box-shadow 0.2s ease; 
}
.hover-lift:hover { 
  transform: translateY(-4px); 
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.08) !important; 
}

.border-dashed { 
  border-style: dashed !important; 
  border-width: 2px !important; 
}

.modal-overlay { 
  position: fixed; 
  top: 0; 
  left: 0; 
  right: 0; 
  bottom: 0; 
  background: rgba(0, 0, 0, 0.6); 
  backdrop-filter: blur(4px); 
  z-index: 2000; 
}

.animate-fade-in { 
  animation: fadeIn 0.35s ease-out; 
}

.animate-modal {
  animation: modalPop 0.25s ease-out;
}

@keyframes fadeIn { 
  from { opacity: 0; transform: translateY(4px); } 
  to { opacity: 1; transform: translateY(0); } 
}

@keyframes modalPop {
  from { opacity: 0; transform: scale(0.96); }
  to { opacity: 1; transform: scale(1); }
}

.border-theme { 
  border-color: var(--border-color) !important; 
}

.extra-small {
  font-size: 0.75rem;
}

.text-truncate-2 {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.page-toolbar-actions { 
  width: auto; 
}

.profile-selector { 
  min-width: 230px; 
}

.profile-select { 
  width: 100%; 
  min-width: 0; 
}

.transition-all {
  transition: all 0.2s ease;
}

@media (max-width: 767.98px) {
  .vaccinations-page {
    padding-left: 0.6rem !important;
    padding-right: 0.6rem !important;
  }

  .page-toolbar {
    flex-direction: column;
    align-items: stretch !important;
    gap: 0.75rem;
    margin-bottom: 1rem !important;
  }

  .page-toolbar-actions { 
    width: 100%; 
    flex-direction: column;
    align-items: stretch !important;
  }

  .profile-selector,
  .page-toolbar-actions .btn {
    width: 100%;
    min-width: 0;
  }
}
</style>
