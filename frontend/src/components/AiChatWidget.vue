<template>
  <div class="ai-chat-widget" :style="widgetStyle">
    <div 
      class="chat-icon-trigger shadow-lg border border-white border-opacity-25" 
      @mousedown="handleMouseDown"
      @touchstart="handleTouchStart"
      @click="handleTriggerClick" 
      :class="{ 'active': isOpen, 'is-dragging': isDragging }"
      title="Nhấn để mở / Kéo thả để đổi vị trí"
    >
      <i v-if="!isOpen" class="bi bi-robot fs-3"></i>
      <i v-else class="bi bi-x-lg fs-4"></i>
      <div v-if="!isOpen" class="notification-dot"></div>
    </div>

    <transition name="slide-up">
      <div v-if="isOpen" class="chat-window shadow-2xl rounded-4 overflow-hidden d-flex flex-column bg-theme-card border border-theme" :style="chatWindowStyle">
        <div class="chat-header p-3 bg-primary text-white d-flex justify-content-between align-items-center shadow-sm">
          <div class="d-flex align-items-center gap-2">
            <div class="header-bot-avatar" @click="goToAiConsulting" title="Mở trang chi tiết tư vấn">
              <i class="bi bi-robot"></i>
            </div>
            <div>
              <h6 class="mb-0 fw-bold">Chatbot Tư vấn Sức khỏe</h6>
              <small class="opacity-75">Trực tuyến</small>
            </div>
          </div>
          <div class="d-flex gap-1 align-items-center">
            <button v-if="messages.length > 0" class="btn btn-sm btn-link text-white p-1" @click="resetWidgetSession" title="Tạo cuộc trò chuyện mới">
              <i class="bi bi-arrow-clockwise"></i>
            </button>
            <button class="btn btn-sm btn-link text-white p-1" @click="goToAiConsulting" title="Mở rộng toàn trang">
              <i class="bi bi-arrows-angle-expand"></i>
            </button>
            <button class="btn btn-sm btn-link text-white p-1" @click="toggleChat" title="Thu nhỏ">
              <i class="bi bi-dash-lg"></i>
            </button>
          </div>
        </div>

        <div class="chat-body flex-grow-1 overflow-auto p-3 custom-scrollbar bg-theme-light bg-opacity-50" ref="chatBody">
          <div class="welcome-msg mb-4 text-center p-3 rounded-4 bg-theme-card border border-theme shadow-sm">
            <div class="welcome-bot-avatar mx-auto mb-2">
              <i class="bi bi-robot"></i>
            </div>
            <p class="small text-theme-muted mb-0">Xin chào! Tôi là trợ lý AI. Tôi có thể giúp bạn giải đáp thắc mắc về sức khỏe dựa trên hồ sơ của bạn.</p>
          </div>

          <div
            v-for="(msg, index) in messages"
            :key="index"
            class="msg-wrapper mb-3 d-flex"
            :class="msg.role === 'user' ? 'justify-content-end' : 'justify-content-start align-items-start gap-2'"
          >
            <div v-if="msg.role === 'bot'" class="bot-avatar">
              <i class="bi bi-robot"></i>
            </div>
            <div class="msg-bubble shadow-sm" :class="msg.role === 'user' ? 'mine bg-primary text-white' : 'other bg-theme-card text-theme-main border border-theme'">
              <div class="msg-text" v-html="formatContent(msg.content)"></div>

              <div v-if="msg.role === 'bot' && (msg.warningSigns?.length || msg.recommendations?.length || msg.sources?.length)" class="mt-2 pt-2 border-top border-theme">
                <div v-if="msg.warningSigns?.length" class="ai-warning-box mb-2 p-2 rounded-3">
                  <div class="extra-small fw-bold text-danger mb-1"><i class="bi bi-exclamation-triangle-fill me-1"></i>Cảnh báo:</div>
                  <ul class="list-unstyled extra-small mb-0 d-flex flex-column gap-1">
                    <li v-for="(sign, sIdx) in msg.warningSigns" :key="sIdx" class="d-flex align-items-start gap-1 text-danger">
                      <i class="bi bi-exclamation-circle-fill flex-shrink-0 mt-1"></i>
                      <span class="ai-item-text">{{ cleanListItem(sign) }}</span>
                    </li>
                  </ul>
                </div>
                <div v-if="msg.recommendations?.length" class="ai-rec-box p-2 rounded-3" :class="{ 'mb-2': msg.sources?.length }">
                  <div class="extra-small fw-bold text-success mb-1"><i class="bi bi-lightbulb-fill me-1"></i>Gợi ý:</div>
                  <ul class="list-unstyled extra-small mb-0 d-flex flex-column gap-1">
                    <li v-for="(rec, rIdx) in msg.recommendations" :key="rIdx" class="d-flex align-items-start gap-1 text-theme-main">
                      <i class="bi bi-check2-circle text-success flex-shrink-0 mt-1"></i>
                      <span class="ai-item-text">{{ cleanListItem(rec) }}</span>
                    </li>
                  </ul>
                </div>
                <div v-if="msg.sources?.length" class="d-flex flex-wrap align-items-center gap-1 pt-1">
                  <span class="extra-small text-theme-muted"><i class="bi bi-journal-medical text-primary me-1"></i>Nguồn:</span>
                  <span v-for="(src, srcIdx) in msg.sources" :key="srcIdx" class="badge bg-primary bg-opacity-10 text-primary border border-primary-subtle rounded-pill fw-normal" style="font-size: 0.65rem;">
                    {{ src }}
                  </span>
                </div>
              </div>
            </div>
          </div>

          <div v-if="loading" class="msg-wrapper mb-3 d-flex justify-content-start align-items-start gap-2">
            <div class="bot-avatar">
              <i class="bi bi-robot"></i>
            </div>
            <div class="msg-bubble other bg-theme-card border border-theme shadow-sm py-2 px-3">
              <div class="typing-dots"><span></span><span></span><span></span></div>
            </div>
          </div>
        </div>

        <div class="chat-footer p-3 bg-theme-card border-top border-theme">
          <div class="input-group shadow-sm rounded-pill overflow-hidden border border-theme bg-theme-light">
            <input type="text" class="form-control border-0 bg-transparent py-2 px-3 text-theme-main shadow-none" 
                   v-model="inputMsg" @keyup.enter="sendMsg" placeholder="Nhập câu hỏi..." />
            <button class="btn btn-primary border-0 px-3" @click="sendMsg" :disabled="!inputMsg.trim() || loading">
              <i class="bi bi-send-fill"></i>
            </button>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue';
import { useRouter } from 'vue-router';
import axios from 'axios';

const router = useRouter();
const isOpen = ref(false);
const loading = ref(false);
const inputMsg = ref('');
const messages = ref([]);
const chatBody = ref(null);
const currentSessionId = ref(null);

const posX = ref(null);
const posY = ref(null);
const isDragging = ref(false);
let hasMoved = false;
let startPointerX = 0;
let startPointerY = 0;
let initialWidgetX = 0;
let initialWidgetY = 0;

const initPosition = () => {
  const w = window.innerWidth;
  const h = window.innerHeight;
  posX.value = Math.max(20, w - 85);
  posY.value = Math.max(20, h - 85);
};

const clamp = (val, min, max) => Math.min(Math.max(val, min), max);

const onPointerDown = (clientX, clientY) => {
  if (posX.value === null || posY.value === null) initPosition();
  hasMoved = false;
  isDragging.value = false;
  startPointerX = clientX;
  startPointerY = clientY;
  initialWidgetX = posX.value;
  initialWidgetY = posY.value;
};

const onPointerMove = (clientX, clientY) => {
  const dx = clientX - startPointerX;
  const dy = clientY - startPointerY;
  if (!hasMoved && Math.hypot(dx, dy) > 5) {
    hasMoved = true;
    isDragging.value = true;
  }
  if (hasMoved) {
    const maxX = window.innerWidth - 75;
    const maxY = window.innerHeight - 75;
    posX.value = clamp(initialWidgetX + dx, 15, maxX);
    posY.value = clamp(initialWidgetY + dy, 15, maxY);
  }
};

const onPointerUp = () => {
  if (hasMoved) {
    const midX = window.innerWidth / 2;
    if (posX.value + 30 < midX) {
      posX.value = 20;
    } else {
      posX.value = window.innerWidth - 80;
    }
    posY.value = clamp(posY.value, 20, window.innerHeight - 85);
  }
  isDragging.value = false;
};

const handleMouseDown = (e) => {
  if (e.button !== 0) return;
  onPointerDown(e.clientX, e.clientY);

  const onMouseMove = (ev) => onPointerMove(ev.clientX, ev.clientY);
  const onMouseUp = () => {
    window.removeEventListener('mousemove', onMouseMove);
    window.removeEventListener('mouseup', onMouseUp);
    onPointerUp();
  };
  window.addEventListener('mousemove', onMouseMove);
  window.addEventListener('mouseup', onMouseUp);
};

const handleTouchStart = (e) => {
  if (!e.touches || e.touches.length === 0) return;
  const touch = e.touches[0];
  onPointerDown(touch.clientX, touch.clientY);

  const onTouchMove = (ev) => {
    if (ev.touches && ev.touches.length > 0) {
      onPointerMove(ev.touches[0].clientX, ev.touches[0].clientY);
    }
  };
  const onTouchEnd = () => {
    window.removeEventListener('touchmove', onTouchMove);
    window.removeEventListener('touchend', onTouchEnd);
    onPointerUp();
  };
  window.addEventListener('touchmove', onTouchMove, { passive: true });
  window.addEventListener('touchend', onTouchEnd);
};

const handleTriggerClick = () => {
  if (hasMoved) return;
  toggleChat();
};

const handleWindowResize = () => {
  if (posX.value !== null && posY.value !== null) {
    const midX = window.innerWidth / 2;
    posX.value = (posX.value + 30 < midX) ? 20 : window.innerWidth - 80;
    posY.value = clamp(posY.value, 20, window.innerHeight - 85);
  }
};

onMounted(() => {
  initPosition();
  window.addEventListener('resize', handleWindowResize);
});

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleWindowResize);
});

const widgetStyle = computed(() => {
  if (posX.value === null || posY.value === null) {
    return { bottom: '25px', right: '25px' };
  }
  return {
    left: `${posX.value}px`,
    top: `${posY.value}px`,
    bottom: 'auto',
    right: 'auto',
    transition: isDragging.value ? 'none' : 'left 0.3s cubic-bezier(0.2, 0.9, 0.3, 1), top 0.2s ease-out'
  };
});

const isLeftSide = computed(() => {
  if (posX.value === null) return false;
  return (posX.value + 30) < (window.innerWidth / 2);
});

const isTopHalf = computed(() => {
  if (posY.value === null) return false;
  return (posY.value + 30) < (window.innerHeight / 2);
});

const chatWindowStyle = computed(() => {
  const style = {};
  if (isLeftSide.value) {
    style.left = '0';
    style.right = 'auto';
  } else {
    style.right = '0';
    style.left = 'auto';
  }

  if (isTopHalf.value) {
    style.top = '70px';
    style.bottom = 'auto';
  } else {
    style.bottom = '75px';
    style.top = 'auto';
  }
  return style;
});

const toggleChat = () => {
  isOpen.value = !isOpen.value;
  if (isOpen.value) {
    nextTick(scrollToBottom);
  }
};

const resetWidgetSession = () => {
  currentSessionId.value = null;
  messages.value = [];
};

const formatContent = (text) => {
  if (!text) return '';
  return String(text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|\n)\s*[\*\-]\s+/g, '$1• ')
    .replace(/\n/g, '<br/>');
};

const cleanListItem = (text) => {
  if (!text) return '';
  return String(text)
    .replace(/\*\*/g, '')
    .replace(/^\s*[\*\-•]+\s+/, '')
    .trim();
};

const scrollToBottom = () => {
  if (chatBody.value) {
    chatBody.value.scrollTop = chatBody.value.scrollHeight;
  }
};

const goToAiConsulting = () => {
  isOpen.value = false;
  router.push({
    path: '/ai-consulting',
    query: currentSessionId.value ? { sessionId: currentSessionId.value } : {}
  });
};

const sendMsg = async () => {
  if (!inputMsg.value.trim() || loading.value) return;

  const text = inputMsg.value.trim();
  messages.value.push({ role: 'user', content: text });
  inputMsg.value = '';
  loading.value = true;
  nextTick(scrollToBottom);

  try {
    const res = await axios.post('/ai-consulting/ask', {
      question: text,
      profileId: null,
      sessionId: currentSessionId.value
    });
    if (res.data.sessionId) {
      currentSessionId.value = res.data.sessionId;
    }
    messages.value.push({
      role: 'bot',
      content: res.data.answer,
      recommendations: res.data.recommendations || [],
      warningSigns: res.data.warningSigns || [],
      sources: res.data.sources || []
    });
  } catch (err) {
    const errorMessage = err.response?.data?.answer
      || err.response?.data?.message
      || 'Xin lỗi, hệ thống đang gặp sự cố. Bạn vui lòng thử lại sau nhé!';
    messages.value.push({ role: 'bot', content: errorMessage });
  } finally {
    loading.value = false;
    nextTick(scrollToBottom);
  }
};
</script>

<style scoped>
.ai-chat-widget { position: fixed; z-index: 1050; }

.chat-icon-trigger {
  width: 60px; height: 60px; background: #0d6efd; color: white; border-radius: 50%;
  display: flex; align-items: center; justify-content: center; cursor: grab;
  transition: transform 0.2s, background 0.3s;
  user-select: none;
  -webkit-user-drag: none;
  touch-action: none;
}
.chat-icon-trigger:hover { transform: scale(1.08); background: #0a58ca; }
.chat-icon-trigger:active, .chat-icon-trigger.is-dragging { cursor: grabbing; transform: scale(1.05); }
.chat-icon-trigger.active { background: #6c757d; }

.notification-dot {
  position: absolute; top: 2px; right: 2px; width: 12px; height: 12px;
  background: #ffc107; border-radius: 50%; border: 2px solid white;
}

.chat-window {
  width: min(360px, calc(100vw - 40px));
  height: min(520px, calc(100dvh - 120px));
  position: absolute;
}

.header-bot-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #ffffff;
  color: #0d6efd;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 1.1rem;
  border: 2px solid rgba(255, 255, 255, 0.7);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
  cursor: pointer;
}

.bot-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #0d6efd;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 0.85rem;
  margin-top: 2px;
}

.welcome-bot-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #0d6efd;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 1rem;
}

.extra-small { font-size: 0.75rem; }

.chat-body {
  overflow-x: hidden !important;
  min-width: 0;
}

.msg-wrapper {
  min-width: 0;
  max-width: 100%;
}

.msg-bubble {
  max-width: 85%;
  min-width: 0;
  padding: 10px 14px;
  border-radius: 18px;
  font-size: 0.9rem;
  line-height: 1.45;
  white-space: normal;
  word-wrap: break-word;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.msg-text,
.ai-item-text {
  flex: 1;
  min-width: 0;
  white-space: normal;
  word-wrap: break-word;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.ai-warning-box {
  background-color: rgba(220, 53, 69, 0.08);
  border: 1px solid rgba(220, 53, 69, 0.25);
  max-width: 100%;
  min-width: 0;
}
.ai-rec-box {
  background-color: rgba(16, 185, 129, 0.08);
  border: 1px solid rgba(16, 185, 129, 0.25);
  max-width: 100%;
  min-width: 0;
}
.msg-bubble.mine { border-bottom-right-radius: 4px; }
.msg-bubble.other { border-top-left-radius: 4px; }

.typing-dots span { display: inline-block; width: 6px; height: 6px; background: #adb5bd; border-radius: 50%; margin-right: 3px; animation: bounce 1.4s infinite ease-in-out; }
.typing-dots span:nth-child(2) { animation-delay: 0.2s; }
.typing-dots span:nth-child(3) { animation-delay: 0.4s; }
@keyframes bounce { 0%, 80%, 100% { transform: scale(0); } 40% { transform: scale(1); } }

.slide-up-enter-active, .slide-up-leave-active { transition: all 0.3s ease; }
.slide-up-enter-from, .slide-up-leave-to { opacity: 0; transform: translateY(20px) scale(0.95); }

.custom-scrollbar::-webkit-scrollbar { width: 4px; }
.custom-scrollbar::-webkit-scrollbar-thumb { background: var(--border-color); border-radius: 10px; }
.border-theme { border-color: var(--border-color) !important; }

@media (max-width: 576px) {
  .chat-window {
    width: calc(100vw - 24px);
    right: -8px;
    height: min(70dvh, calc(100dvh - 110px));
  }
}
</style>
