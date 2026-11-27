<template>
  <div class="container-fluid py-2 animate-fade-in medications-page">
    <!-- Toolbar đồng bộ với Appointments, Profiles, BodyMetrics -->
    <div class="d-flex justify-content-between align-items-center mb-4 page-toolbar">
      <h3 class="fw-bold mb-0 text-theme-main">
        <i class="bi bi-capsule-pill text-primary me-2"></i>Lịch uống thuốc
      </h3>

      <div class="row g-2 page-toolbar-actions align-items-center">
        <div class="col-12 col-sm-7">
          <div class="profile-selector shadow-sm rounded-pill bg-theme-card ps-3 pe-2 py-1 border border-theme d-flex align-items-center">
            <i class="bi bi-person-circle text-primary me-2"></i>
            <select 
              class="form-select border-0 bg-transparent fw-semibold text-theme-main profile-select py-0" 
              v-model="selectedProfileId" 
              @change="fetchData" 
              style="box-shadow: none;"
            >
              <option v-for="p in profiles" :key="p.id" :value="p.id" class="bg-theme-card text-theme-main">
                {{ p.fullName }} ({{ p.profileName }})
              </option>
            </select>
          </div>
        </div>
        <div class="col-12 col-sm-5">
          <button v-if="canEdit" class="btn btn-primary shadow-sm rounded-pill px-3 py-1.5 fw-bold text-nowrap w-100 d-inline-flex align-items-center justify-content-center" @click="openCreateModal">
            <i class="bi bi-plus-circle me-1"></i> Thêm liệu trình
          </button>
        </div>
      </div>
    </div>

    <!-- Thanh trạng thái Telegram tinh gọn, sắc sảo -->
    <div class="p-3 rounded-4 bg-theme-card border border-theme shadow-sm mb-4 d-flex justify-content-between align-items-center flex-wrap gap-2">
      <div class="d-flex align-items-center gap-2.5 min-w-0">
        <div 
          class="p-2 rounded-3 d-flex align-items-center justify-content-center flex-shrink-0"
          :class="telegramStatus.connected ? 'bg-success bg-opacity-10 text-success' : 'bg-primary bg-opacity-10 text-primary'"
          style="width: 38px; height: 38px;"
        >
          <i class="bi bi-telegram fs-5"></i>
        </div>
        <div class="min-w-0">
          <div class="d-flex align-items-center gap-2 flex-wrap">
            <span class="fw-bold text-theme-main small">
              {{ telegramStatus.connected ? 'Nhắc nhở qua Telegram đang bật' : 'Nhận thông báo uống thuốc qua Telegram' }}
            </span>
            <span v-if="telegramStatus.connected" class="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 rounded-pill extra-small">
              #{{ telegramStatus.chatId }}
            </span>
          </div>
          <div class="extra-small text-theme-muted text-truncate">
            {{ telegramStatus.connected 
               ? 'Hệ thống tự động nhắn tin điện thoại và chuông web trước mỗi cữ uống.' 
               : 'Liên kết bot Telegram để nhận tin nhắn nhắc nhở trực tiếp trên điện thoại trước giờ uống.' }}
          </div>
        </div>
      </div>

      <div class="d-flex align-items-center gap-2 flex-shrink-0">
        <template v-if="telegramStatus.connected">
          <button class="btn btn-sm btn-outline-success rounded-pill px-2.5 py-1 extra-small fw-bold" @click="sendTelegramTest" :disabled="testingTelegram">
            <span v-if="testingTelegram" class="spinner-border spinner-border-sm me-1"></span>
            <i v-else class="bi bi-send me-1"></i> Thử nghiệm
          </button>
          <button class="btn btn-sm btn-link text-danger text-decoration-none extra-small py-1 px-1.5" @click="disconnectTelegram">
            Hủy kết nối
          </button>
        </template>
        <template v-else>
          <button class="btn btn-sm btn-primary rounded-pill px-3 py-1 extra-small fw-bold shadow-sm" @click="openTelegramModal">
            <i class="bi bi-link-45deg me-1"></i> Kết nối ngay
          </button>
        </template>
      </div>
    </div>

    <!-- Thanh chuyển Tab chuẩn -->
    <ul class="nav nav-pills mb-4 bg-theme-light p-1 rounded-pill border border-theme d-inline-flex" role="tablist">
      <li class="nav-item">
        <button 
          class="nav-link rounded-pill px-4 py-2 fw-bold d-flex align-items-center gap-2" 
          :class="{ 'active': activeTab === 'reminders' }" 
          @click="activeTab = 'reminders'"
        >
          <i class="bi bi-clock-history"></i>
          <span>Lịch uống theo ngày</span>
          <span 
            class="badge rounded-pill ms-1 extra-small"
            :class="activeTab === 'reminders' ? 'bg-primary text-white' : 'bg-secondary bg-opacity-25 text-theme-muted'"
          >
            {{ todayReminders.length }}
          </span>
        </button>
      </li>
      <li class="nav-item">
        <button 
          class="nav-link rounded-pill px-4 py-2 fw-bold d-flex align-items-center gap-2" 
          :class="{ 'active': activeTab === 'courses' }" 
          @click="activeTab = 'courses'"
        >
          <i class="bi bi-list-check"></i>
          <span>Danh sách liệu trình</span>
          <span 
            class="badge rounded-pill ms-1 extra-small"
            :class="activeTab === 'courses' ? 'bg-primary text-white' : 'bg-secondary bg-opacity-25 text-theme-muted'"
          >
            {{ courses.length }}
          </span>
        </button>
      </li>
    </ul>

        <div v-if="activeTab === 'reminders'">
      <!-- Thanh điều hướng chọn ngày linh hoạt -->
      <div class="d-flex justify-content-between align-items-center flex-wrap gap-2 p-3 bg-theme-card rounded-4 border border-theme shadow-sm mb-4">
        <div class="d-flex align-items-center gap-2">
          <button class="btn btn-sm btn-light bg-theme-light border-theme rounded-circle p-1" style="width: 32px; height: 32px;" @click="changeDate(-1)" title="Ngày trước">
            <i class="bi bi-chevron-left text-theme-main extra-small"></i>
          </button>
          <button 
            class="btn btn-sm rounded-pill px-3 py-1 extra-small fw-bold"
            :class="isCurrentDateToday ? 'btn-primary' : 'btn-outline-primary'"
            @click="setToday"
          >
            Hôm nay
          </button>
          <button class="btn btn-sm btn-light bg-theme-light border-theme rounded-circle p-1" style="width: 32px; height: 32px;" @click="changeDate(1)" title="Ngày sau">
            <i class="bi bi-chevron-right text-theme-main extra-small"></i>
          </button>
          <div class="fw-bold small text-theme-main ms-2 d-inline-flex align-items-center">
            <i class="bi bi-calendar3 text-primary me-2"></i>
            <span>{{ formattedDateDisplay }}</span>
          </div>
        </div>

        <div class="d-flex align-items-center gap-2">
          <input 
            type="date" 
            class="form-control form-control-sm bg-theme-light text-theme-main border-theme rounded-pill px-3 py-1 extra-small" 
            v-model="selectedDate" 
            @change="fetchReminders"
            style="width: 145px;"
          />
          <span class="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25 rounded-pill px-2.5 py-1 extra-small fw-bold">
            {{ dailySummary.taken }}/{{ dailySummary.total }} cữ đã uống ({{ dailySummary.percent }}%)
          </span>
        </div>
      </div>

      <div v-if="remindersLoading" class="text-center py-5">
        <div class="spinner-border text-primary" role="status"></div>
        <p class="text-theme-muted mt-2 small">Đang tải lịch uống thuốc...</p>
      </div>

      <!-- Trạng thái trống -->
      <div v-else-if="todayReminders.length === 0" class="text-center py-5 bg-theme-card rounded-4 shadow-sm border border-dashed border-theme">
        <i class="bi bi-calendar2-check display-4 opacity-25 text-theme-muted"></i>
        <h5 class="fw-bold mt-3 text-theme-main">Không có cữ thuốc nào trong ngày này</h5>
        <p class="text-theme-muted small mb-3">Tất cả cữ thuốc đã hoàn thành hoặc hồ sơ này chưa có liệu trình trong khoảng thời gian này.</p>
        <button v-if="canEdit" class="btn btn-outline-primary rounded-pill px-4 btn-sm fw-bold" @click="openCreateModal">
          <i class="bi bi-plus-lg me-1"></i> Thêm liệu trình mới
        </button>
      </div>

      <!-- Danh sách cữ thuốc phân nhóm theo Buổi trong ngày -->
      <div v-else class="d-flex flex-column gap-4">
        <div v-for="session in sessionGroups" :key="session.id" class="session-block bg-theme-card p-3 p-md-4 rounded-4 border border-theme shadow-sm">
          <!-- Session Header -->
          <div class="d-flex justify-content-between align-items-center mb-3 pb-2 border-bottom border-theme flex-wrap gap-2">
            <div class="d-flex align-items-center gap-2">
              <i :class="['bi', session.icon, 'fs-5']"></i>
              <h6 class="fw-bold text-theme-main mb-0">{{ session.title }}</h6>
              <span class="badge bg-theme-light text-theme-muted border border-theme extra-small">
                {{ session.timeRange }}
              </span>
              <span class="badge bg-primary bg-opacity-10 text-primary extra-small rounded-pill">
                {{ session.reminders.length }} cữ
              </span>
            </div>

            <!-- Nút bấm đánh dấu uống cả buổi -->
            <button 
              v-if="canEdit && hasPendingInSession(session)" 
              class="btn btn-sm btn-outline-success rounded-pill px-3 py-1 extra-small fw-bold d-inline-flex align-items-center gap-1 shadow-xs"
              @click="takeAllInSession(session)"
            >
              <i class="bi bi-check2-all"></i>
              <span>Đã uống cả buổi</span>
            </button>
          </div>

          <!-- Danh sách cữ trong buổi -->
          <div class="d-flex flex-column gap-2.5">
            <div 
              v-for="rem in session.reminders" 
              :key="rem.id" 
              class="reminder-item-row p-3 rounded-3 bg-theme-light border border-theme shadow-xs d-flex align-items-center justify-content-between transition-all"
              :class="{
                'border-success border-opacity-50': rem.status === 'TAKEN',
                'border-danger border-opacity-50': rem.isOverdue,
                'opacity-75': rem.status === 'SKIPPED'
              }"
            >
              <!-- Bên trái: Giờ + Tên thuốc + Liều lượng -->
              <div class="d-flex align-items-center gap-3 min-w-0 flex-grow-1 me-3">
                <!-- Badge giờ -->
                <div 
                  class="time-badge-box text-center flex-shrink-0 px-3 py-2 rounded-3 fw-bold"
                  :class="rem.status === 'TAKEN' ? 'bg-success text-white' : (rem.isOverdue ? 'bg-danger text-white' : (rem.status === 'SKIPPED' ? 'bg-secondary text-white' : 'bg-primary text-white'))"
                >
                  <div class="extra-small opacity-75 lh-1">Cữ</div>
                  <div class="fs-5 fw-bold lh-sm mt-0.5">{{ rem.time }}</div>
                </div>

                <div class="min-w-0 flex-grow-1">
                  <div class="d-flex align-items-center gap-2 mb-1 flex-wrap">
                    <h6 class="fw-bold mb-0 text-theme-main text-truncate" :title="rem.medicineName">
                      {{ rem.medicineName }}
                    </h6>

                    <span v-if="rem.status === 'TAKEN'" class="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 rounded-pill extra-small">
                      <i class="bi bi-check-circle-fill me-1"></i>Đã uống
                    </span>
                    <span v-else-if="rem.isOverdue" class="badge bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25 rounded-pill extra-small">
                      <i class="bi bi-exclamation-triangle-fill me-1"></i>Quá giờ
                    </span>
                    <span v-else-if="rem.status === 'SKIPPED'" class="badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25 rounded-pill extra-small">
                      Đã bỏ qua
                    </span>
                    <span v-else class="badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25 rounded-pill extra-small">
                      <i class="bi bi-clock me-1"></i>Chờ uống
                    </span>
                  </div>

                  <div class="small text-theme-muted text-truncate" :title="`Liều: ${rem.dosage} • Thời điểm: ${rem.timing}`">
                    <span>Liều: <strong class="text-theme-main">{{ rem.dosage }}</strong></span>
                    <span class="mx-2">•</span>
                    <span>Thời điểm: <strong class="text-theme-main">{{ rem.timing }}</strong></span>
                    <span v-if="rem.profileName" class="mx-2">•</span>
                    <span v-if="rem.profileName" class="extra-small text-theme-muted">{{ rem.profileName }}</span>
                  </div>
                </div>
              </div>

              <!-- Bên phải: Nút bấm trạng thái -->
              <div v-if="canEdit" class="d-flex align-items-center gap-2 flex-shrink-0">
                <template v-if="rem.status === 'PENDING'">
                  <button 
                    class="btn btn-sm btn-success rounded-pill px-3 py-1.5 fw-bold shadow-sm d-flex align-items-center gap-1 text-nowrap extra-small"
                    @click="updateStatus(rem.id, 'TAKEN')"
                  >
                    <i class="bi bi-check-lg"></i>
                    <span>Đã uống</span>
                  </button>
                  <button 
                    class="btn btn-sm btn-outline-secondary rounded-pill px-2.5 py-1.5 text-nowrap extra-small"
                    @click="updateStatus(rem.id, 'SKIPPED')"
                  >
                    Bỏ qua
                  </button>
                </template>

                <template v-else>
                  <button 
                    class="btn btn-sm btn-outline-secondary rounded-pill px-3 py-1 text-theme-muted d-flex align-items-center gap-1 text-nowrap extra-small"
                    @click="updateStatus(rem.id, 'PENDING')"
                    title="Hoàn tác trạng thái cữ này"
                  >
                    <i class="bi bi-arrow-counterclockwise"></i>
                    <span>Đặt lại</span>
                  </button>
                </template>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

        <div v-if="activeTab === 'courses'">
      <!-- Thanh tìm kiếm & lọc liệu trình -->
      <div class="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-3">
        <div class="search-input-wrapper position-relative" style="width: min(100%, 320px);">
          <i class="bi bi-search position-absolute top-50 start-0 translate-middle-y ms-3 text-theme-muted small"></i>
          <input
            type="text"
            class="form-control form-control-sm bg-theme-light text-theme-main border-theme rounded-pill ps-5 pe-3"
            v-model="courseSearchQuery"
            placeholder="Tìm theo tên thuốc, ghi chú..."
          />
        </div>

        <div class="d-flex align-items-center gap-1.5 flex-wrap">
          <button 
            class="btn btn-sm rounded-pill px-3 py-1 extra-small fw-bold"
            :class="courseStatusFilter === 'ALL' ? 'btn-primary' : 'btn-outline-secondary'"
            @click="courseStatusFilter = 'ALL'"
          >
            Tất cả ({{ courses.length }})
          </button>
          <button 
            class="btn btn-sm rounded-pill px-3 py-1 extra-small fw-bold"
            :class="courseStatusFilter === 'ACTIVE' ? 'btn-success' : 'btn-outline-secondary'"
            @click="courseStatusFilter = 'ACTIVE'"
          >
            Đang điều trị ({{ activeCoursesCount }})
          </button>
          <button 
            v-if="upcomingCoursesCount > 0"
            class="btn btn-sm rounded-pill px-3 py-1 extra-small fw-bold"
            :class="courseStatusFilter === 'UPCOMING' ? 'btn-info text-dark' : 'btn-outline-secondary'"
            @click="courseStatusFilter = 'UPCOMING'"
          >
            Chưa bắt đầu ({{ upcomingCoursesCount }})
          </button>
          <button 
            class="btn btn-sm rounded-pill px-3 py-1 extra-small fw-bold"
            :class="courseStatusFilter === 'COMPLETED' ? 'btn-secondary text-white' : 'btn-outline-secondary'"
            @click="courseStatusFilter = 'COMPLETED'"
          >
            Đã kết thúc ({{ completedCoursesCount }})
          </button>
        </div>
      </div>

      <div v-if="loading" class="text-center py-5">
        <div class="spinner-border text-primary" role="status"></div>
        <p class="text-theme-muted mt-2 small">Đang tải danh sách liệu trình...</p>
      </div>

      <!-- Trạng thái trống -->
      <div v-else-if="filteredCourses.length === 0" class="text-center py-5 bg-theme-card rounded-4 shadow-sm border border-dashed border-theme">
        <i class="bi bi-clipboard-plus display-4 opacity-25 text-theme-muted"></i>
        <p class="mt-3 text-theme-muted">
          {{ courseSearchQuery || courseStatusFilter !== 'ALL' ? 'Không tìm thấy liệu trình phù hợp với bộ lọc.' : 'Chưa có liệu trình nào cho hồ sơ này.' }}
        </p>
        <button v-if="canEdit" class="btn btn-primary rounded-pill px-4 btn-sm fw-bold" @click="openCreateModal">
          <i class="bi bi-plus-lg me-1"></i> Thêm liệu trình đầu tiên
        </button>
      </div>

      <!-- Lưới thẻ 3 cột chuẩn -->
      <div v-else class="row row-cols-1 row-cols-md-2 row-cols-lg-3 g-4">
        <div class="col" v-for="course in filteredCourses" :key="course.id">
          <div class="card bg-theme-card h-100 shadow-sm border border-theme rounded-4 overflow-hidden hover-lift">
            <div class="card-body p-4 d-flex flex-column justify-content-between">
              <div>
                <!-- Header thẻ: Icon + Menu 3 chấm -->
                <div class="d-flex justify-content-between align-items-start mb-3">
                  <div class="bg-primary bg-opacity-10 p-3 rounded-3 text-primary">
                    <i class="bi bi-capsule fs-4"></i>
                  </div>
                  <div v-if="canEdit" class="dropdown">
                    <button class="btn btn-light bg-theme-light text-theme-main btn-sm rounded-circle border border-theme shadow-sm" data-bs-toggle="dropdown">
                      <i class="bi bi-three-dots-vertical"></i>
                    </button>
                    <ul class="dropdown-menu dropdown-menu-end shadow-lg border border-theme p-2 bg-theme-card">
                      <li>
                        <button class="dropdown-item rounded-2 text-theme-main small py-1.5" @click="editCourse(course)">
                          <i class="bi bi-pencil me-2 text-primary"></i>Chỉnh sửa
                        </button>
                      </li>
                      <li><hr class="dropdown-divider border-theme my-1"></li>
                      <li>
                        <button class="dropdown-item text-danger rounded-2 small py-1.5" @click="deleteCourse(course.id)">
                          <i class="bi bi-trash me-2"></i>Xóa liệu trình
                        </button>
                      </li>
                    </ul>
                  </div>
                </div>

                <!-- Tên thuốc & Trạng thái -->
                <h5 class="fw-bold text-theme-main mb-1 text-truncate" :title="course.medicineName">
                  {{ course.medicineName }}
                </h5>
                <div class="mb-3">
                  <span class="badge rounded-pill px-3 border border-opacity-25" :class="getAutoStatusClass(course)">
                    {{ formatAutoStatus(course) }}
                  </span>
                </div>

                <!-- Thông tin chi tiết -->
                <div class="info-item d-flex align-items-center gap-2 mb-2 text-theme-muted small">
                  <i class="bi bi-droplet flex-shrink-0 text-primary"></i>
                  <span>Liều dùng: <strong class="text-theme-main">{{ formatDosageDisplay(course) }}</strong></span>
                </div>
                <div class="info-item d-flex align-items-center gap-2 mb-2 text-theme-muted small">
                  <i class="bi bi-repeat flex-shrink-0 text-primary"></i>
                  <span>Tần suất: <strong class="text-theme-main">{{ course.frequency }}</strong> ({{ course.timing }})</span>
                </div>
                <div class="info-item d-flex align-items-center gap-2 mb-2 text-theme-muted small">
                  <i class="bi bi-calendar3 flex-shrink-0 text-primary"></i>
                  <span>{{ formatDate(course.startDate) }} - {{ formatDate(course.endDate) }} ({{ course.duration }} ngày)</span>
                </div>

                <!-- Giờ nhắc đã cấu hình -->
                <div v-if="course.reminderTimes && course.reminderTimes.length > 0" class="d-flex align-items-center gap-1.5 flex-wrap mb-2">
                  <i class="bi bi-clock extra-small text-theme-muted"></i>
                  <span v-for="t in course.reminderTimes" :key="t" class="badge bg-theme-light text-primary border border-theme extra-small">
                    {{ t }}
                  </span>
                </div>

                <!-- Ghi chú nếu có -->
                <div v-if="course.notes" class="mt-2 p-2 rounded-2 bg-theme-light border border-theme small text-theme-muted">
                  <i class="bi bi-info-circle me-1 text-primary"></i>{{ course.notes }}
                </div>
              </div>

              <!-- Tỷ lệ tuân thủ điều trị thực tế ở đáy thẻ -->
              <div class="mt-3 pt-3 border-top border-theme">
                <div class="d-flex justify-content-between align-items-center text-theme-muted extra-small mb-1.5">
                  <span>Tuân thủ uống thuốc</span>
                  <span class="fw-bold" :class="course.adherenceRate >= 80 ? 'text-success' : (course.adherenceRate >= 50 ? 'text-warning' : 'text-danger')">
                    {{ course.adherenceRate }}% ({{ course.takenDoses }}/{{ course.dueDoses }} cữ)
                  </span>
                </div>
                <div class="progress bg-theme-light border border-theme" style="height: 6px;">
                  <div 
                    class="progress-bar rounded-pill" 
                    :class="course.adherenceRate >= 80 ? 'bg-success' : (course.adherenceRate >= 50 ? 'bg-warning' : 'bg-danger')"
                    :style="{ width: Math.min(course.adherenceRate, 100) + '%' }"
                  ></div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

        <div v-if="showModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showModal = false">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 overflow-hidden border border-theme" style="max-width: 550px;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light">
          <h5 class="mb-0 fw-bold text-theme-main">
            <i class="bi bi-capsule-pill text-primary me-2"></i>{{ editingId ? 'Cập nhật liệu trình' : 'Thêm liệu trình thuốc mới' }}
          </h5>
          <button class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showModal = false"></button>
        </div>

        <form @submit.prevent="submitForm" class="p-4 bg-theme-card">
          <!-- Chọn thuốc -->
          <div class="mb-3 position-relative" ref="medicineSearchBoxRef">
            <div class="d-flex justify-content-between align-items-center mb-1">
              <label class="form-label small fw-bold text-theme-main mb-0">Thuốc điều trị <span class="text-danger">*</span></label>
              <button type="button" class="btn btn-link btn-sm text-primary p-0 extra-small text-decoration-none" @click="showAddMedicineModal = true">
                + Yêu cầu thêm vào danh mục chung
              </button>
            </div>

            <!-- Trường hợp chưa chọn thuốc hoặc đang tìm kiếm / đổi thuốc -->
            <div v-if="!selectedMedicineName" class="position-relative">
              <div class="input-group">
                <span class="input-group-text bg-theme-light border-theme text-theme-muted">
                  <i class="bi bi-search"></i>
                </span>
                <input 
                  ref="medicineInputRef"
                  type="text" 
                  class="form-control bg-theme-light text-theme-main border-theme" 
                  v-model="medicineSearchQuery" 
                  placeholder="Gõ tìm thuốc trong hệ thống hoặc nhập tên thuốc mới..." 
                  @focus="showMedicineSuggestions = true"
                  @keydown.esc="showMedicineSuggestions = false"
                  @keydown.enter.prevent="handleMedicineEnter"
                >
                <!-- Nút Xóa nhanh từ khóa để gõ thuốc khác -->
                <button 
                  v-if="medicineSearchQuery" 
                  type="button" 
                  class="btn bg-theme-light border-theme border-start-0 text-theme-muted px-2.5" 
                  title="Xóa nhanh từ khóa"
                  @click="clearMedicineSearch"
                >
                  <i class="bi bi-x-circle-fill"></i>
                </button>
                <!-- Nút mũi tên mở/đóng danh sách gợi ý -->
                <button 
                  type="button" 
                  class="btn bg-theme-light border-theme border-start-0 text-theme-muted px-2.5" 
                  :title="showMedicineSuggestions ? 'Đóng gợi ý (Esc)' : 'Mở danh sách gợi ý'"
                  @click="showMedicineSuggestions = !showMedicineSuggestions"
                >
                  <i class="bi" :class="showMedicineSuggestions ? 'bi-chevron-up' : 'bi-chevron-down'"></i>
                </button>
              </div>

              <!-- Gợi ý danh mục thuốc -->
              <div 
                v-if="showMedicineSuggestions" 
                class="position-absolute w-100 shadow-lg z-3 mt-1 rounded-3 border border-theme bg-theme-card overflow-hidden"
              >
                <!-- Thanh tiêu đề gợi ý & nút Đóng -->
                <div class="d-flex justify-content-between align-items-center px-3 py-1.5 bg-theme-light border-bottom border-theme extra-small">
                  <span class="text-theme-muted fw-semibold">
                    <i class="bi bi-list-ul me-1"></i>
                    {{ medicineSearchQuery.trim() ? `Gợi ý phù hợp (${filteredMedicines.length})` : `Danh mục thuốc có sẵn (${filteredMedicines.length})` }}
                  </span>
                  <button 
                    type="button" 
                    class="btn btn-sm btn-link text-decoration-none text-theme-muted p-0 fw-semibold" 
                    @click.stop="showMedicineSuggestions = false"
                  >
                    Đóng <i class="bi bi-x-lg ms-1"></i>
                  </button>
                </div>

                <ul class="list-group list-group-flush overflow-auto mb-0" style="max-height: 220px;">
                  <!-- Thuốc trong danh mục hệ thống -->
                  <li 
                    v-for="m in filteredMedicines" 
                    :key="m.id" 
                    class="list-group-item list-group-item-action bg-theme-card text-theme-main border-theme d-flex justify-content-between align-items-center py-2" 
                    @click="selectMedicine(m)"
                    style="cursor: pointer;"
                  >
                    <div>
                      <span class="fw-bold">{{ m.name }}</span>
                      <span class="text-theme-muted ms-2 small">({{ m.unit }})</span>
                    </div>
                    <div class="d-flex align-items-center gap-1.5">
                      <span class="badge bg-primary bg-opacity-10 text-primary extra-small">Hệ thống</span>
                      <i class="bi bi-plus-circle text-primary"></i>
                    </div>
                  </li>

                  <!-- Thông báo nếu không tìm thấy trong hệ thống -->
                  <li v-if="filteredMedicines.length === 0 && medicineSearchQuery.trim()" class="list-group-item bg-theme-card text-theme-muted text-center py-2 extra-small">
                    Không có trong danh mục sẵn có. Bạn có thể nhấn chọn bên dưới để dùng trực tiếp tên thuốc này.
                  </li>

                  <!-- Tùy chọn dùng ngay tên thuốc người dùng vừa gõ (tự do / ngoài danh mục) -->
                  <li 
                    v-if="medicineSearchQuery.trim() && !hasExactMatchMedicine" 
                    class="list-group-item list-group-item-action bg-success bg-opacity-10 text-success border-theme d-flex justify-content-between align-items-center py-2 fw-semibold"
                    @click="useCustomMedicine(medicineSearchQuery.trim())"
                    style="cursor: pointer;"
                    title="Nhấn để lưu trực tiếp tên thuốc này vào liệu trình của bạn mà không cần duyệt"
                  >
                    <div class="text-truncate me-2">
                      <i class="bi bi-plus-circle-fill me-1.5"></i>
                      <span>Dùng tên thuốc: <strong>"{{ medicineSearchQuery.trim() }}"</strong></span>
                      <div class="extra-small text-muted fw-normal">Thuốc riêng của bạn, lưu trực tiếp không cần có sẵn</div>
                    </div>
                    <span class="badge bg-success text-white extra-small px-2 py-1 flex-shrink-0">Dùng ngay</span>
                  </li>
                </ul>
              </div>
            </div>

            <!-- Khi ĐÃ CHỌN thuốc: Thẻ hiển thị rõ ràng và nút Đổi thuốc khác -->
            <div v-else class="p-2.5 bg-primary bg-opacity-10 border border-primary border-opacity-25 rounded-3 d-flex justify-content-between align-items-center">
              <div class="d-flex align-items-center gap-2">
                <i class="bi bi-check-circle-fill text-primary fs-5"></i>
                <div>
                  <div class="extra-small text-muted">Thuốc điều trị đã chọn:</div>
                  <strong class="text-primary">{{ selectedMedicineName }}</strong>
                  <span v-if="form.medicineId" class="badge bg-primary bg-opacity-25 text-primary ms-2 extra-small">Thuốc hệ thống</span>
                  <span v-else class="badge bg-secondary bg-opacity-25 text-secondary ms-2 extra-small">Thuốc tự nhập</span>
                </div>
              </div>
              <button 
                type="button" 
                class="btn btn-sm btn-outline-primary rounded-pill extra-small py-1 px-3 d-inline-flex align-items-center fw-semibold shadow-xs" 
                @click="changeMedicine"
                title="Nhấn để gõ tìm hoặc đổi sang thuốc khác"
              >
                <i class="bi bi-arrow-repeat me-1.5"></i> Đổi thuốc khác
              </button>
            </div>
          </div>

          <!-- Liều lượng & Tần suất -->
          <div class="row g-3 mb-3">
            <div class="col-12 col-md-6">
              <label class="form-label small fw-bold text-theme-main">Liều dùng mỗi lần <span class="text-danger">*</span></label>
              <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="form.dosage" placeholder="VD: 1 viên, 5ml, 1 gói..." required>
            </div>
            <div class="col-12 col-md-6">
              <label class="form-label small fw-bold text-theme-main">Tần suất uống <span class="text-danger">*</span></label>
              <select class="form-select bg-theme-light text-theme-main border-theme" v-model="form.frequency" @change="initReminderTimes" required>
                <option value="1 lần/ngày">1 lần / ngày</option>
                <option value="2 lần/ngày">2 lần / ngày</option>
                <option value="3 lần/ngày">3 lần / ngày</option>
                <option value="4 lần/ngày">4 lần / ngày</option>
              </select>
            </div>
          </div>

          <!-- Khung giờ nhắc nhở trong ngày -->
          <div class="mb-3">
            <div class="d-flex justify-content-between align-items-center mb-1">
              <label class="form-label small fw-bold text-theme-main mb-0">Giờ nhắc nhở trong ngày <span class="text-danger">*</span></label>
              <small class="text-theme-muted extra-small">Có thể chỉnh sửa giờ tùy ý</small>
            </div>
            <div class="row g-2">
              <div 
                v-for="(time, index) in form.reminderTimes" 
                :key="index" 
                :class="form.reminderTimes.length === 1 ? 'col-12' : 'col-6'"
              >
                <div class="input-group">
                  <span class="input-group-text bg-theme-light border-theme text-theme-muted small fw-semibold px-2.5">
                    <i class="bi bi-clock me-1 text-primary"></i>Cữ {{ index + 1 }}
                  </span>
                  <input 
                    type="time" 
                    class="form-control bg-theme-light text-theme-main border-theme fw-semibold px-2" 
                    v-model="form.reminderTimes[index]" 
                    required
                  >
                </div>
              </div>
            </div>
          </div>

          <!-- Thời điểm uống -->
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main mb-1">Thời điểm uống</label>
            <div class="row g-2">
              <div class="col-6 col-sm-3" v-for="t in timingOptions" :key="t.value">
                <input class="btn-check" type="radio" :value="t.value" :id="'opt_' + t.value" v-model="form.timing">
                <label class="btn btn-outline-secondary btn-sm w-100 text-truncate" :for="'opt_' + t.value">
                  {{ t.label }}
                </label>
              </div>
            </div>
          </div>

          <!-- Ngày bắt đầu & Số ngày -->
          <div class="row g-3 mb-3">
            <div class="col-12 col-md-6">
              <label class="form-label small fw-bold text-theme-main">Ngày bắt đầu <span class="text-danger">*</span></label>
              <SmartDateInput class="form-control bg-theme-light text-theme-main border-theme" v-model="form.startDate" required />
            </div>
            <div class="col-12 col-md-6">
              <label class="form-label small fw-bold text-theme-main">Thời gian (ngày) <span class="text-danger">*</span></label>
              <input type="number" class="form-control bg-theme-light text-theme-main border-theme" v-model="form.durationInDays" min="1" max="365" required>
            </div>
          </div>

          <!-- Ghi chú -->
          <div class="mb-4">
            <label class="form-label small fw-bold text-theme-main">Ghi chú thêm</label>
            <textarea class="form-control bg-theme-light text-theme-main border-theme" v-model="form.notes" rows="2" placeholder="Uống nhiều nước ấm, tránh uống cùng sữa..."></textarea>
          </div>

          <!-- Submit -->
          <div class="d-grid">
            <button type="submit" class="btn btn-primary rounded-pill py-2 fw-bold" :disabled="submitting">
              <span v-if="submitting" class="spinner-border spinner-border-sm me-2"></span>
              {{ editingId ? 'Lưu thay đổi' : 'Lưu liệu trình' }}
            </button>
          </div>
        </form>
      </div>
    </div>

        <div v-if="showAddMedicineModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showAddMedicineModal = false" style="z-index: 2150;">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 overflow-hidden border border-theme" style="max-width: 440px;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light">
          <h6 class="mb-0 fw-bold text-theme-main">Thêm thuốc vào danh mục</h6>
          <button class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showAddMedicineModal = false"></button>
        </div>
        <form @submit.prevent="submitMedicineRequest" class="p-4 bg-theme-card">
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Tên thuốc <span class="text-danger">*</span></label>
            <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="medicineRequest.name" placeholder="VD: Panadol, Amlodipin..." required>
          </div>
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Đơn vị tính <span class="text-danger">*</span></label>
            <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="medicineRequest.unit" placeholder="VD: Viên, Gói, Chai..." required>
          </div>
          <div class="mb-3">
            <label class="form-label small fw-bold text-theme-main">Mô tả / Công dụng</label>
            <textarea class="form-control bg-theme-light text-theme-main border-theme" v-model="medicineRequest.description" rows="2" placeholder="Thuốc huyết áp, giảm đau..."></textarea>
          </div>
          <button type="submit" class="btn btn-primary w-100 rounded-pill py-2 fw-bold" :disabled="requesting">
            <span v-if="requesting" class="spinner-border spinner-border-sm me-2"></span> Thêm & Chọn ngay
          </button>
        </form>
      </div>
    </div>

        <div v-if="showTelegramModal" class="modal-overlay d-flex align-items-center justify-content-center p-3" @click.self="showTelegramModal = false" style="z-index: 2200;">
      <div class="bg-theme-card rounded-4 shadow-lg w-100 overflow-hidden border border-theme" style="max-width: 480px;">
        <div class="p-3 border-bottom border-theme d-flex justify-content-between align-items-center bg-theme-light">
          <div class="d-flex align-items-center gap-2">
            <i class="bi bi-telegram fs-5 text-primary"></i>
            <h6 class="mb-0 fw-bold text-theme-main">Kết nối Telegram nhận thông báo</h6>
          </div>
          <button class="btn-close" :class="{'btn-close-white': isDarkMode}" @click="showTelegramModal = false"></button>
        </div>

        <div class="p-4 bg-theme-card">
          <div class="p-3 rounded-3 bg-theme-light border border-theme mb-3">
            <div class="d-flex align-items-start gap-2">
              <span class="badge bg-primary rounded-circle px-2 py-1">1</span>
              <div>
                <div class="fw-bold small text-theme-main">Mở Bot Telegram & bấm nút START</div>
                <p class="extra-small text-theme-muted mb-2">Bấm nút bên dưới để mở ứng dụng Telegram, sau đó bấm <strong>START</strong> để kích hoạt bot.</p>
                <a :href="telegramStatus.botInviteLink" target="_blank" class="btn btn-sm btn-primary rounded-pill px-3 fw-bold">
                  <i class="bi bi-box-arrow-up-right me-1"></i> Mở Telegram ngay
                </a>
              </div>
            </div>
          </div>

          <div class="p-3 rounded-3 bg-theme-light border border-theme mb-3">
            <div class="d-flex align-items-start gap-2">
              <span class="badge bg-success rounded-circle px-2 py-1">2</span>
              <div class="flex-grow-1">
                <div class="fw-bold small text-theme-main">Xác nhận hoàn tất</div>
                <p class="extra-small text-theme-muted mb-2">Sau khi đã bấm nút START trên Telegram, bấm nút bên dưới để hệ thống nhận diện:</p>
                <button class="btn btn-sm btn-success rounded-pill px-3 py-1.5 fw-bold w-100" @click="connectTelegramAuto" :disabled="connectingTelegram">
                  <span v-if="connectingTelegram" class="spinner-border spinner-border-sm me-1"></span>
                  <i v-else class="bi bi-check2-circle me-1"></i> Tôi đã bấm START rồi (Hoàn tất)
                </button>
              </div>
            </div>
          </div>

          <div class="border-top border-theme pt-3">
            <a href="#" class="extra-small text-theme-muted text-decoration-none d-flex align-items-center justify-content-between" @click.prevent="showManualInput = !showManualInput">
              <span>Hoặc tự nhập mã Chat ID thủ công</span>
              <i class="bi" :class="showManualInput ? 'bi-chevron-up' : 'bi-chevron-down'"></i>
            </a>
            <div v-if="showManualInput" class="mt-2">
              <div class="input-group input-group-sm">
                <input type="text" class="form-control bg-theme-light text-theme-main border-theme" v-model="manualChatId" placeholder="VD: 7942650831">
                <button class="btn btn-outline-primary fw-bold" @click="connectTelegramManual" :disabled="!manualChatId.trim() || connectingTelegram">
                  Lưu ID
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted, computed, nextTick } from 'vue';
import axios from 'axios';
import { toast } from '@/utils/toast';
import SmartDateInput from '@/components/common/SmartDateInput.vue';

const activeTab = ref('reminders');
const courses = ref([]);
const profiles = ref([]);
const todayReminders = ref([]);
const medicines = ref([]);
const selectedProfileId = ref(null);
const canEdit = ref(false);
const loading = ref(true);
const remindersLoading = ref(true);
const showModal = ref(false);
const showAddMedicineModal = ref(false);
const submitting = ref(false);
const requesting = ref(false);
const editingId = ref(null);

const selectedDate = ref(new Date().toISOString().split('T')[0]);
const courseSearchQuery = ref('');
const courseStatusFilter = ref('ALL');

const isDarkMode = computed(() => document.documentElement.getAttribute('data-bs-theme') === 'dark');

// Telegram State
const telegramStatus = ref({
  connected: false,
  chatId: null,
  botUsername: 'Suc_khoe_dien_tu_Bot',
  botInviteLink: 'https://t.me/Suc_khoe_dien_tu_Bot'
});
const showTelegramModal = ref(false);
const showManualInput = ref(false);
const manualChatId = ref('');
const connectingTelegram = ref(false);
const testingTelegram = ref(false);

const medicineSearchQuery = ref('');
const showMedicineSuggestions = ref(false);
const selectedMedicineName = ref('');
const medicineSearchBoxRef = ref(null);
const medicineInputRef = ref(null);

const filteredMedicines = computed(() => {
  if (!medicineSearchQuery.value) return medicines.value;
  const q = medicineSearchQuery.value.toLowerCase().trim();
  return medicines.value.filter(m => m.name.toLowerCase().includes(q));
});

const hasExactMatchMedicine = computed(() => {
  if (!medicineSearchQuery.value.trim()) return false;
  const q = medicineSearchQuery.value.toLowerCase().trim();
  return medicines.value.some(m => m.name.toLowerCase() === q);
});

const selectMedicine = (m) => {
  form.medicineId = m.id;
  form.medicineName = m.name;
  form.unit = m.unit || 'viên';
  selectedMedicineName.value = m.name;
  medicineSearchQuery.value = m.name;
  showMedicineSuggestions.value = false;
};

const useCustomMedicine = (name) => {
  form.medicineId = null;
  form.medicineName = name;
  form.unit = 'viên';
  selectedMedicineName.value = name;
  medicineSearchQuery.value = name;
  showMedicineSuggestions.value = false;
};

const clearSelectedMedicine = () => {
  form.medicineId = '';
  form.medicineName = '';
  selectedMedicineName.value = '';
  medicineSearchQuery.value = '';
  showMedicineSuggestions.value = false;
};

const clearMedicineSearch = () => {
  medicineSearchQuery.value = '';
  showMedicineSuggestions.value = true;
  nextTick(() => {
    medicineInputRef.value?.focus();
  });
};

const handleMedicineEnter = () => {
  if (!showMedicineSuggestions.value) {
    showMedicineSuggestions.value = true;
    return;
  }
  if (filteredMedicines.value && filteredMedicines.value.length > 0) {
    selectMedicine(filteredMedicines.value[0]);
  } else if (medicineSearchQuery.value.trim()) {
    useCustomMedicine(medicineSearchQuery.value.trim());
  }
};

const changeMedicine = () => {
  const prevName = selectedMedicineName.value;
  clearSelectedMedicine();
  medicineSearchQuery.value = prevName;
  showMedicineSuggestions.value = true;
  nextTick(() => {
    if (medicineInputRef.value) {
      medicineInputRef.value.focus();
      medicineInputRef.value.select();
    }
  });
};

const handleGlobalClick = (e) => {
  if (medicineSearchBoxRef.value && !medicineSearchBoxRef.value.contains(e.target)) {
    showMedicineSuggestions.value = false;
  }
};

const timingOptions = [
  { value: 'Trước ăn', label: 'Trước ăn' },
  { value: 'Sau ăn', label: 'Sau ăn' },
  { value: 'Trong khi ăn', label: 'Trong bữa' },
  { value: 'Trước khi đi ngủ', label: 'Trước ngủ' }
];

const form = reactive({
  medicineId: '',
  medicineName: '',
  unit: 'viên',
  dosage: '',
  frequency: '2 lần/ngày',
  timing: 'Sau ăn',
  startDate: new Date().toISOString().split('T')[0],
  durationInDays: 7,
  reminderTimes: ['08:00', '20:00'],
  notes: ''
});

const initReminderTimes = () => {
  const count = parseInt(form.frequency);
  if (count === 1) form.reminderTimes = ['08:00'];
  else if (count === 2) form.reminderTimes = ['08:00', '20:00'];
  else if (count === 3) form.reminderTimes = ['08:00', '12:00', '20:00'];
  else if (count === 4) form.reminderTimes = ['08:00', '12:00', '16:00', '20:00'];
};

const medicineRequest = reactive({
  name: '',
  unit: '',
  description: ''
});

// Điều hướng ngày
const isCurrentDateToday = computed(() => {
  const todayStr = new Date().toISOString().split('T')[0];
  return selectedDate.value === todayStr;
});

const formattedDateDisplay = computed(() => {
  if (!selectedDate.value) return '';
  const d = new Date(selectedDate.value);
  if (Number.isNaN(d.getTime())) return '';
  const weekdays = ['Chủ Nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy'];
  const prefix = isCurrentDateToday.value ? 'Hôm nay - ' : '';
  return `${prefix}${weekdays[d.getDay()]}, ${d.toLocaleDateString('vi-VN')}`;
});

const changeDate = (days) => {
  const d = new Date(selectedDate.value);
  d.setDate(d.getDate() + days);
  selectedDate.value = d.toISOString().split('T')[0];
  fetchReminders();
};

const setToday = () => {
  selectedDate.value = new Date().toISOString().split('T')[0];
  fetchReminders();
};

// Phân nhóm cữ thuốc theo Buổi
const sessionGroups = computed(() => {
  const morning = [];
  const noon = [];
  const afternoon = [];
  const evening = [];

  todayReminders.value.forEach(rem => {
    const hour = parseInt(rem.time.split(':')[0], 10);
    if (hour < 11) {
      morning.push(rem);
    } else if (hour < 14) {
      noon.push(rem);
    } else if (hour < 18) {
      afternoon.push(rem);
    } else {
      evening.push(rem);
    }
  });

  return [
    {
      id: 'morning',
      title: 'Buổi sáng',
      timeRange: '05:00 - 11:00',
      icon: 'bi-brightness-alt-high-fill text-warning',
      reminders: morning
    },
    {
      id: 'noon',
      title: 'Buổi trưa',
      timeRange: '11:00 - 14:00',
      icon: 'bi-sun-fill text-warning',
      reminders: noon
    },
    {
      id: 'afternoon',
      title: 'Buổi chiều',
      timeRange: '14:00 - 18:00',
      icon: 'bi-cloud-sun-fill text-primary',
      reminders: afternoon
    },
    {
      id: 'evening',
      title: 'Buổi tối',
      timeRange: '18:00 - 23:59',
      icon: 'bi-moon-stars-fill text-info',
      reminders: evening
    }
  ].filter(s => s.reminders.length > 0);
});

const hasPendingInSession = (session) => {
  return session.reminders.some(r => r.status === 'PENDING');
};

const takeAllInSession = async (session) => {
  const pendingIds = session.reminders.filter(r => r.status === 'PENDING').map(r => r.id);
  if (pendingIds.length === 0) return;
  try {
    await axios.post('/api/medications/reminders/batch-status', {
      ids: pendingIds,
      status: 'TAKEN'
    });
    toast.success(`Đã đánh dấu uống tất cả ${pendingIds.length} cữ thuốc ${session.title.toLowerCase()}!`);
    fetchReminders();
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  }
};

const dailySummary = computed(() => {
  const total = todayReminders.value.length;
  const taken = todayReminders.value.filter(r => r.status === 'TAKEN').length;
  const percent = total > 0 ? Math.round((taken / total) * 100) : 0;
  return { total, taken, percent };
});

const getCourseStatus = (course) => {
  if (course.status === 'STOPPED') return 'STOPPED';
  const now = new Date();
  now.setHours(0, 0, 0, 0);
  const start = new Date(course.startDate);
  start.setHours(0, 0, 0, 0);
  const end = new Date(course.endDate);
  end.setHours(23, 59, 59, 999);

  if (now < start) return 'UPCOMING';
  if (now > end || course.status === 'COMPLETED') return 'COMPLETED';
  return 'ACTIVE';
};

const activeCoursesCount = computed(() => courses.value.filter(c => getCourseStatus(c) === 'ACTIVE').length);
const completedCoursesCount = computed(() => courses.value.filter(c => getCourseStatus(c) === 'COMPLETED').length);
const upcomingCoursesCount = computed(() => courses.value.filter(c => getCourseStatus(c) === 'UPCOMING').length);

const filteredCourses = computed(() => {
  let list = courses.value;
  if (courseStatusFilter.value !== 'ALL') {
    list = list.filter(c => getCourseStatus(c) === courseStatusFilter.value);
  }
  if (courseSearchQuery.value.trim()) {
    const q = courseSearchQuery.value.toLowerCase().trim();
    list = list.filter(c =>
      (c.medicineName && c.medicineName.toLowerCase().includes(q)) ||
      (c.notes && c.notes.toLowerCase().includes(q)) ||
      (c.dosage && c.dosage.toLowerCase().includes(q))
    );
  }
  return list;
});

const formatDosageDisplay = (course) => {
  if (!course.dosage) return '---';
  const dosage = course.dosage.trim();
  const unit = (course.unit || '').trim();
  if (unit && dosage.toLowerCase().endsWith(unit.toLowerCase())) {
    return dosage;
  }
  return `${dosage} (${unit})`;
};

const fetchData = async () => {
  loading.value = true;
  try {
    const url = selectedProfileId.value ? `/api/medications?profileId=${selectedProfileId.value}` : '/api/medications';
    const res = await axios.get(url);
    courses.value = res.data.courses || [];
    profiles.value = res.data.profiles || [];
    medicines.value = res.data.medicines || [];
    selectedProfileId.value = res.data.currentProfileId;
    canEdit.value = res.data.canEdit;
    fetchReminders();
  } catch (err) {
    console.error("Lỗi tải dữ liệu", err);
  } finally {
    loading.value = false;
  }
};

const fetchReminders = async () => {
  remindersLoading.value = true;
  try {
    const res = await axios.get(`/api/medications/today-reminders?profileId=${selectedProfileId.value || ''}&date=${selectedDate.value}`);
    todayReminders.value = res.data;
  } catch (err) {
    console.error("Lỗi tải lịch nhắc", err);
  } finally {
    remindersLoading.value = false;
  }
};

const submitMedicineRequest = async () => {
  requesting.value = true;
  try {
    const res = await axios.post('/api/medicines/request', medicineRequest);
    if (res.data.success) {
      toast.success(res.data.message);
      showAddMedicineModal.value = false;
      if (res.data.medicine) {
        selectMedicine(res.data.medicine);
      }
      medicineRequest.name = '';
      medicineRequest.unit = '';
      medicineRequest.description = '';
      fetchData();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || "Lỗi gửi yêu cầu");
  } finally {
    requesting.value = false;
  }
};

const updateStatus = async (reminderId, status) => {
  try {
    await axios.post(`/api/medications/reminders/${reminderId}/status`, { status });
    fetchReminders();
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  }
};

const openCreateModal = () => {
  editingId.value = null;
  form.medicineId = '';
  form.medicineName = '';
  selectedMedicineName.value = '';
  medicineSearchQuery.value = '';
  showMedicineSuggestions.value = false;
  form.dosage = '';
  form.frequency = '2 lần/ngày';
  form.timing = 'Sau ăn';
  form.startDate = new Date().toISOString().split('T')[0];
  form.durationInDays = 7;
  form.reminderTimes = ['08:00', '20:00'];
  form.notes = '';
  showModal.value = true;
};

const editCourse = (course) => {
  editingId.value = course.id;
  form.medicineId = course.medicineId;
  form.medicineName = course.medicineName;
  selectedMedicineName.value = course.medicineName;
  medicineSearchQuery.value = course.medicineName;
  showMedicineSuggestions.value = false;
  form.dosage = course.dosage;
  form.frequency = course.frequency;
  form.timing = course.timing;
  form.startDate = course.startDate;
  form.durationInDays = course.duration;
  form.notes = course.notes || '';
  if (course.reminderTimes && course.reminderTimes.length > 0) {
    form.reminderTimes = [...course.reminderTimes];
  } else {
    initReminderTimes();
  }
  showModal.value = true;
};

const submitForm = async () => {
  if (!form.medicineId && !form.medicineName) {
    toast.error("Vui lòng tìm và chọn hoặc nhập tên thuốc!");
    return;
  }
  submitting.value = true;
  try {
    const payload = {
      ...form,
      id: editingId.value,
      profileId: selectedProfileId.value,
      medicineId: form.medicineId ? Number(form.medicineId) : null,
      medicineName: form.medicineName || selectedMedicineName.value || null
    };
    const res = await axios.post('/api/medications', payload);
    if (res.data.success) {
      toast.success(res.data.message);
      showModal.value = false;
      fetchData();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  } finally {
    submitting.value = false;
  }
};

const deleteCourse = async (id) => {
  if (!await toast.confirm("Xác nhận xóa", "Xóa liệu trình sẽ xóa toàn bộ lịch nhắc liên quan. Tiếp tục?")) return;
  try {
    const res = await axios.delete(`/api/medications/${id}`);
    if (res.data.success) {
      toast.success("Xóa liệu trình thành công!");
      fetchData();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || err.message);
  }
};

const formatDate = (dateStr) => {
  if (!dateStr) return '---';
  return new Date(dateStr).toLocaleDateString('vi-VN');
};

const getAutoStatusClass = (course) => {
  const st = getCourseStatus(course);
  if (st === 'UPCOMING') return 'bg-info bg-opacity-10 text-info border-info';
  if (st === 'COMPLETED' || st === 'STOPPED') return 'bg-secondary bg-opacity-10 text-secondary border-secondary';
  return 'bg-success bg-opacity-10 text-success border-success';
};

const formatAutoStatus = (course) => {
  const st = getCourseStatus(course);
  if (st === 'UPCOMING') return 'Chưa bắt đầu';
  if (st === 'COMPLETED') return 'Đã kết thúc';
  if (st === 'STOPPED') return 'Đã dừng';
  return 'Đang điều trị';
};

// Telegram Methods
const fetchTelegramStatus = async () => {
  try {
    const res = await axios.get('/api/telegram/status');
    if (res.data.success) {
      telegramStatus.value = res.data;
    }
  } catch (err) {
    console.error('Lỗi lấy trạng thái Telegram', err);
  }
};

const openTelegramModal = () => {
  showTelegramModal.value = true;
  manualChatId.value = '';
  showManualInput.value = false;
};

const connectTelegramAuto = async () => {
  connectingTelegram.value = true;
  try {
    const res = await axios.post('/api/telegram/connect', {});
    if (res.data.success) {
      toast.success(res.data.message || 'Kết nối Telegram thành công!');
      showTelegramModal.value = false;
      await fetchTelegramStatus();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || 'Chưa tìm thấy tin nhắn START từ bạn trên Telegram.');
  } finally {
    connectingTelegram.value = false;
  }
};

const connectTelegramManual = async () => {
  if (!manualChatId.value.trim()) return;
  connectingTelegram.value = true;
  try {
    const res = await axios.post('/api/telegram/connect', { chatId: manualChatId.value.trim() });
    if (res.data.success) {
      toast.success(res.data.message || 'Kết nối Telegram thành công!');
      showTelegramModal.value = false;
      manualChatId.value = '';
      await fetchTelegramStatus();
    }
  } catch (err) {
    toast.error(err.response?.data?.message || 'Lỗi khi lưu Telegram Chat ID.');
  } finally {
    connectingTelegram.value = false;
  }
};

const disconnectTelegram = async () => {
  if (!confirm('Bạn có chắc muốn hủy nhận thông báo qua Telegram không?')) return;
  try {
    const res = await axios.post('/api/telegram/disconnect');
    if (res.data.success) {
      toast.success('Đã hủy liên kết Telegram.');
      await fetchTelegramStatus();
    }
  } catch (err) {
    toast.error('Lỗi khi hủy liên kết.');
  }
};

const sendTelegramTest = async () => {
  testingTelegram.value = true;
  try {
    const res = await axios.post('/api/telegram/test');
    if (res.data.success) {
      toast.success(res.data.message || 'Đã gửi thông báo kiểm tra đến Telegram!');
    }
  } catch (err) {
    toast.error(err.response?.data?.message || 'Lỗi khi gửi thông báo test.');
  } finally {
    testingTelegram.value = false;
  }
};

onMounted(() => {
  fetchData();
  fetchTelegramStatus();
  document.addEventListener('pointerdown', handleGlobalClick);
});

onUnmounted(() => {
  document.removeEventListener('pointerdown', handleGlobalClick);
});
</script>

<style scoped>
.nav-pills .nav-link {
  color: var(--text-muted);
  font-weight: 600;
  border: 1px solid transparent;
  transition: all 0.2s ease;
}
.nav-pills .nav-link.active {
  background-color: var(--bg-card);
  color: var(--primary-color) !important;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.08);
  border-color: var(--border-color);
}

.extra-small {
  font-size: 0.75rem;
}
.shadow-xs {
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04);
}

.hover-lift {
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.hover-lift:hover {
  transform: translateY(-2px);
  box-shadow: 0 0.5rem 1rem rgba(0, 0, 0, 0.08) !important;
}

.time-badge-box {
  min-width: 76px;
}

.reminder-item-row {
  transition: all 0.2s ease;
}
.reminder-item-row:hover {
  border-color: var(--bs-primary) !important;
}

.modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  backdrop-filter: blur(4px);
  z-index: 2100;
}

.page-toolbar-actions {
  width: min(100%, 520px);
}
.profile-selector {
  width: 100%;
}
.profile-select {
  min-width: 0;
  width: 100%;
}

@media (max-width: 767.98px) {
  .page-toolbar-actions {
    width: 100%;
  }
}
</style>
