<template>
  <div class="map-layout-container border-top border-theme bg-theme-main">
    <!-- Header thanh công cụ -->
    <header class="map-header bg-theme-card border-bottom border-theme px-3 px-md-4 py-3 z-3">
      <div class="container-fluid p-0">
        <div class="row align-items-center g-3">
          <div class="col-xl-3 col-lg-4">
            <div class="brand-box d-flex align-items-center gap-3">
              <div class="icon-pulse bg-primary text-white shadow-sm">
                <i class="bi bi-geo-alt-fill"></i>
              </div>
              <div class="overflow-hidden">
                <h5 class="fw-bold mb-0 text-theme-main text-truncate">Cơ sở Y tế Gần nhất</h5>
                <div class="status-indicator d-flex align-items-center gap-1.5 mt-0.5">
                  <span class="dot" :class="{ 'pulse': loading }"></span>
                  <span class="extra-small text-theme-muted">{{ statusText }}</span>
                </div>
              </div>
            </div>
          </div>
          
          <div class="col-xl-9 col-lg-8">
            <div class="d-flex flex-wrap justify-content-lg-end align-items-center gap-2">
              <div class="search-engine-box bg-theme-light rounded-pill border border-theme shadow-sm d-flex align-items-center flex-grow-1 flex-md-grow-0" style="min-width: 280px;">
                <i class="bi bi-search text-theme-muted ms-3"></i>
                <input 
                  v-model="searchQuery" 
                  @keyup.enter="handleSearch" 
                  type="text" 
                  class="form-control border-0 bg-transparent shadow-none text-theme-main py-1.5" 
                  placeholder="Nhập tên bệnh viện hoặc khu vực..."
                >
                <button class="btn btn-sm btn-primary rounded-pill px-3 fw-bold m-1" @click="handleSearch" :disabled="loading">
                  Tìm
                </button>
              </div>

              <!-- Quick category filters -->
              <div class="btn-group btn-group-sm rounded-pill border border-theme overflow-hidden bg-theme-light shadow-sm">
                <button 
                  class="btn py-1.5 px-3 extra-small fw-semibold" 
                  :class="activeCategory === 'bệnh viện' ? 'btn-primary text-white' : 'btn-light text-theme-main bg-transparent border-0'"
                  @click="setCategory('bệnh viện')"
                >
                  🏥 Bệnh viện
                </button>
                <button 
                  class="btn py-1.5 px-3 extra-small fw-semibold" 
                  :class="activeCategory === 'nhà thuốc' ? 'btn-primary text-white' : 'btn-light text-theme-main bg-transparent border-0'"
                  @click="setCategory('nhà thuốc')"
                >
                  💊 Nhà thuốc
                </button>
                <button 
                  class="btn py-1.5 px-3 extra-small fw-semibold" 
                  :class="activeCategory === 'phòng khám' ? 'btn-primary text-white' : 'btn-light text-theme-main bg-transparent border-0'"
                  @click="setCategory('phòng khám')"
                >
                  🩺 Phòng khám
                </button>
              </div>

              <button class="btn btn-sm btn-outline-primary rounded-pill px-3 py-1.5 fw-bold shadow-sm d-flex align-items-center gap-1.5" @click="getUserLocation" :disabled="loading">
                <i class="bi bi-crosshair2"></i>
                <span>Gần tôi</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </header>

    <!-- Nội dung chính: Bản đồ + Danh sách -->
    <main class="map-main-content">
      <!-- Vùng hiển thị bản đồ Leaflet -->
      <section class="map-view-area position-relative">
        <div id="leaflet-map" class="absolute-fill"></div>
      </section>

      <!-- Sidebar danh sách cơ sở y tế -->
      <aside class="map-sidebar bg-theme-card border-start border-theme shadow-lg d-flex flex-column">
        <div class="sidebar-header p-3 border-bottom border-theme d-flex justify-content-between align-items-center">
          <div>
            <h6 class="fw-bold text-theme-main mb-0">
              <i class="bi bi-hospital me-1.5 text-primary"></i> 
              {{ loading ? 'Đang tìm kiếm...' : 'Danh sách cơ sở' }}
            </h6>
            <div class="extra-small text-theme-muted mt-0.5" v-if="!loading">
              Tìm thấy {{ facilities.length }} địa điểm phù hợp
            </div>
          </div>
          <div v-if="loading" class="spinner-border spinner-border-sm text-primary"></div>
        </div>

        <div class="sidebar-body flex-grow-1 overflow-auto custom-scrollbar bg-theme-light p-2.5">
          <!-- Loading placeholder -->
          <div v-if="loading && facilities.length === 0" class="p-2">
            <div v-for="i in 4" :key="i" class="skeleton-card mb-2.5 rounded-3 bg-theme-card p-3 border border-theme shadow-sm">
              <div class="placeholder-glow">
                <span class="placeholder col-7 mb-2"></span>
                <span class="placeholder col-4 d-block mb-1"></span>
                <span class="placeholder col-9 extra-small"></span>
              </div>
            </div>
          </div>

          <!-- Empty state -->
          <div v-else-if="facilities.length === 0 && !loading" class="empty-state-box p-4 text-center bg-theme-card rounded-3 m-2 border border-dashed border-theme">
            <i class="bi bi-geo-alt opacity-25 text-theme-muted d-block mb-2 fs-1"></i>
            <h6 class="fw-bold text-theme-main small mb-1">Không tìm thấy địa điểm</h6>
            <p class="text-theme-muted extra-small mb-0">Thử tìm với từ khóa khác hoặc bấm nút "Gần tôi".</p>
          </div>

          <!-- Danh sách kết quả -->
          <div v-else class="d-flex flex-column gap-2">
            <div 
              v-for="f in facilities" 
              :key="f.id" 
              class="facility-card p-3 rounded-3 bg-theme-card border border-theme shadow-sm cursor-pointer transition-all"
              :class="{ 'is-selected border-primary': selectedFacilityId === f.id }"
              @click="focusFacility(f)"
            >
              <div class="d-flex justify-content-between align-items-start mb-1 gap-2">
                <span class="badge rounded-pill extra-small" :class="getTypeBadgeClass(f.type)">
                  {{ f.typeLabel }}
                </span>
                <span class="text-primary fw-bold extra-small text-nowrap">
                  <i class="bi bi-geo-alt me-0.5"></i>{{ formatDistance(f.distance) }}
                </span>
              </div>

              <h6 class="fw-bold text-theme-main mb-1 lh-sm text-truncate-2" :title="f.name">
                {{ f.name }}
              </h6>

              <p class="extra-small text-theme-muted mb-2 text-truncate-2">
                {{ f.address }}
              </p>

              <div class="d-flex align-items-center justify-content-between pt-2 border-top border-theme">
                <span class="extra-small text-theme-muted">
                  {{ f.city || 'Việt Nam' }}
                </span>

                <a 
                  :href="'https://www.google.com/maps/dir/?api=1&destination=' + f.latitude + ',' + f.longitude" 
                  target="_blank" 
                  class="btn btn-sm btn-outline-primary rounded-pill px-3 py-1 extra-small fw-bold d-inline-flex align-items-center gap-1"
                  @click.stop
                >
                  <i class="bi bi-cursor-fill"></i>
                  <span>Chỉ đường</span>
                </a>
              </div>
            </div>
          </div>
        </div>
      </aside>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { toast } from '@/utils/toast';

const loading = ref(false);
const facilities = ref([]);
const searchQuery = ref('');
const activeCategory = ref('bệnh viện');
const statusText = ref('Sẵn sàng');
const selectedFacilityId = ref(null);

let map = null;
let userMarker = null;
let facilityMarkers = [];

// Tọa độ mặc định: Trung tâm Cần Thơ
const DEFAULT_LAT = 10.037;
const DEFAULT_LNG = 105.788;
const userLocation = ref({ lat: DEFAULT_LAT, lng: DEFAULT_LNG });

onMounted(() => {
  initMap();
  getUserLocation();
});

onUnmounted(() => {
  if (map) {
    map.remove();
    map = null;
  }
});

const initMap = () => {
  map = L.map('leaflet-map', {
    center: [DEFAULT_LAT, DEFAULT_LNG],
    zoom: 14,
    zoomControl: true
  });

  // Sử dụng CartoDB Voyager (nền dữ liệu OpenStreetMap trên CDN Cloudflare/Fastly siêu nhanh, không bị nhà mạng VN chặn DNS)
  L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png', {
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>',
    subdomains: 'abcd',
    maxZoom: 20
  }).addTo(map);

  setTimeout(() => {
    if (map) map.invalidateSize();
  }, 300);
};

const getUserLocation = () => {
  if (!navigator.geolocation) {
    fetchFacilities(userLocation.value.lat, userLocation.value.lng, activeCategory.value);
    return;
  }

  statusText.value = 'Đang định vị...';
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      const lat = pos.coords.latitude;
      const lng = pos.coords.longitude;
      userLocation.value = { lat, lng };
      updateUserMarker(lat, lng);
      fetchFacilities(lat, lng, activeCategory.value);
    },
    () => {
      statusText.value = 'Chưa bật GPS (mặc định Cần Thơ)';
      updateUserMarker(DEFAULT_LAT, DEFAULT_LNG);
      fetchFacilities(DEFAULT_LAT, DEFAULT_LNG, activeCategory.value);
    },
    { timeout: 7000 }
  );
};

const updateUserMarker = (lat, lng) => {
  if (!map) return;

  const userIcon = L.divIcon({
    className: 'custom-user-marker',
    html: '<div class="user-pulse-dot"></div>',
    iconSize: [20, 20],
    iconAnchor: [10, 10]
  });

  if (userMarker) {
    userMarker.setLatLng([lat, lng]);
  } else {
    userMarker = L.marker([lat, lng], { icon: userIcon, zIndexOffset: 1000 }).addTo(map);
    userMarker.bindPopup('<strong>Vị trí của bạn</strong>');
  }

  map.setView([lat, lng], 14);
};

const setCategory = (cat) => {
  activeCategory.value = cat;
  searchQuery.value = '';
  fetchFacilities(userLocation.value.lat, userLocation.value.lng, cat);
};

const handleSearch = () => {
  const query = searchQuery.value.trim() || activeCategory.value;
  fetchFacilities(userLocation.value.lat, userLocation.value.lng, query);
};

// Gọi Photon API (dữ liệu OpenStreetMap miễn phí)
const fetchFacilities = async (lat, lng, query) => {
  loading.value = true;
  statusText.value = 'Đang tìm kiếm...';
  clearMarkers();

  try {
    const url = `https://photon.komoot.io/api/?q=${encodeURIComponent(query)}&lat=${lat}&lon=${lng}&limit=25`;
    const res = await fetch(url);
    const data = await res.json();

    const items = [];
    if (data && data.features) {
      data.features.forEach((f, idx) => {
        const props = f.properties || {};
        const coords = f.geometry ? f.geometry.coordinates : null;
        if (!coords || coords.length < 2) return;

        const fLng = coords[0];
        const fLat = coords[1];
        const dist = calculateDistance(lat, lng, fLat, fLng);

        // Phân loại
        const nameLower = (props.name || '').toLowerCase();
        let type = 'CLINIC';
        let typeLabel = 'Phòng khám';
        if (nameLower.includes('bệnh viện') || nameLower.includes('hospital')) {
          type = 'HOSPITAL';
          typeLabel = 'Bệnh viện';
        } else if (nameLower.includes('thuốc') || nameLower.includes('pharmacy')) {
          type = 'PHARMACY';
          typeLabel = 'Nhà thuốc';
        }

        const addressParts = [props.street, props.district, props.city].filter(Boolean);
        const address = addressParts.length > 0 ? addressParts.join(', ') : (props.city || 'Cần Thơ, Việt Nam');

        items.push({
          id: props.osm_id || idx,
          name: props.name || 'Cơ sở Y tế',
          address: address,
          city: props.city || '',
          latitude: fLat,
          longitude: fLng,
          type: type,
          typeLabel: typeLabel,
          distance: dist
        });
      });
    }

    // Sắp xếp theo khoảng cách gần nhất
    items.sort((a, b) => a.distance - b.distance);
    facilities.value = items;
    renderMarkers();
    statusText.value = 'Hoàn tất';
  } catch (err) {
    console.error('Lỗi tìm cơ sở y tế:', err);
    toast.error('Không thể lấy dữ liệu cơ sở y tế lúc này.');
    statusText.value = 'Lỗi kết nối';
  } finally {
    loading.value = false;
  }
};

const renderMarkers = () => {
  if (!map) return;
  clearMarkers();

  facilities.value.forEach(f => {
    const markerColor = f.type === 'HOSPITAL' ? '#ef4444' : (f.type === 'PHARMACY' ? '#10b981' : '#3b82f6');
    const markerIcon = L.divIcon({
      className: 'custom-facility-marker',
      html: `<div class="facility-pin" style="background-color: ${markerColor};"><i class="bi ${f.type === 'HOSPITAL' ? 'bi-hospital-fill' : (f.type === 'PHARMACY' ? 'bi-capsule' : 'bi-plus-circle-fill')}"></i></div>`,
      iconSize: [28, 28],
      iconAnchor: [14, 14]
    });

    const marker = L.marker([f.latitude, f.longitude], { icon: markerIcon }).addTo(map);
    const popupContent = `
      <div style="font-family: inherit; font-size: 0.85rem; max-width: 200px;">
        <strong style="color: #1e293b; display: block; margin-bottom: 4px;">${f.name}</strong>
        <span style="color: #64748b; font-size: 0.75rem;">${f.address}</span>
        <div style="margin-top: 6px;">
          <a href="https://www.google.com/maps/dir/?api=1&destination=${f.latitude},${f.longitude}" target="_blank" style="color: #0d6efd; font-weight: bold; text-decoration: none; font-size: 0.78rem;">
            🧭 Chỉ đường Google Maps &rarr;
          </a>
        </div>
      </div>
    `;
    marker.bindPopup(popupContent);
    facilityMarkers.push({ id: f.id, marker });
  });
};

const clearMarkers = () => {
  if (facilityMarkers.length > 0 && map) {
    facilityMarkers.forEach(m => map.removeLayer(m.marker));
  }
  facilityMarkers = [];
};

const focusFacility = (f) => {
  selectedFacilityId.value = f.id;
  if (!map) return;

  map.setView([f.latitude, f.longitude], 16, { animate: true });
  const target = facilityMarkers.find(m => m.id === f.id);
  if (target) {
    target.marker.openPopup();
  }
};

const calculateDistance = (lat1, lon1, lat2, lon2) => {
  const R = 6371;
  const dLat = (lat2 - lat1) * Math.PI / 180;
  const dLon = (lon2 - lon1) * Math.PI / 180;
  const a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return R * c;
};

const formatDistance = (dist) => {
  if (!dist && dist !== 0) return '';
  if (dist < 1) {
    return Math.round(dist * 1000) + ' m';
  }
  return dist.toFixed(1) + ' km';
};

const getTypeBadgeClass = (type) => {
  switch (type) {
    case 'HOSPITAL': return 'bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25';
    case 'PHARMACY': return 'bg-success bg-opacity-10 text-success border border-success border-opacity-25';
    default: return 'bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25';
  }
};
</script>

<style scoped>
.map-layout-container {
  height: calc(100vh - 65px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.map-header {
  flex-shrink: 0;
}

.map-main-content {
  flex-grow: 1;
  display: flex;
  position: relative;
  overflow: hidden;
}

.map-view-area {
  flex-grow: 1;
  height: 100%;
  position: relative;
}

.absolute-fill {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100%;
  height: 100%;
}

.map-sidebar {
  width: 380px;
  flex-shrink: 0;
  height: 100%;
  z-index: 2;
}

.icon-pulse {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 1.2rem;
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background-color: #10b981;
}

.dot.pulse {
  animation: blink 1s infinite alternate;
}

@keyframes blink {
  from { opacity: 0.3; }
  to { opacity: 1; }
}

.extra-small {
  font-size: 0.75rem;
}

.facility-card {
  transition: all 0.2s ease;
}
.facility-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08) !important;
}

.cursor-pointer {
  cursor: pointer;
}

.text-truncate-2 {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* Marker custom styles */
:deep(.user-pulse-dot) {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background-color: #0d6efd;
  border: 3px solid white;
  box-shadow: 0 0 8px rgba(13, 110, 253, 0.8);
}

:deep(.facility-pin) {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-size: 0.8rem;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.3);
  border: 2px solid white;
}

@media (max-width: 991.98px) {
  .map-main-content {
    flex-direction: column;
  }

  .map-view-area {
    height: 50%;
  }

  .map-sidebar {
    width: 100%;
    height: 50%;
  }
}
</style>
