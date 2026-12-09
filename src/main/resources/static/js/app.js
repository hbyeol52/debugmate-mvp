document.addEventListener("DOMContentLoaded", () => {
  if (document.documentElement.dataset.codemateAppInitialized === "true") return;
  document.documentElement.dataset.codemateAppInitialized = "true";

  const profileModal = document.querySelector(".profile-setup-modal");
  const profileModalClose = document.querySelector(".profile-setup-close");
  if (profileModal && profileModalClose) {
    profileModalClose.addEventListener("click", () => profileModal.remove());
  }

  const roleRadios = document.querySelectorAll('input[name="role"]');
  const seniorBox = document.getElementById("seniorRequirements");
  const careerInput = document.getElementById("careerSummary");
  if (roleRadios.length && seniorBox && careerInput) {
    const syncRole = () => {
      const selected = document.querySelector('input[name="role"]:checked');
      const isSenior = selected && selected.value === "SENIOR";
      seniorBox.hidden = !isSenior;
      careerInput.required = isSenior;
    };
    roleRadios.forEach((radio) => radio.addEventListener("change", syncRole));
    syncRole();
  }

  const menuToggle = document.querySelector(".menu-toggle");
  const primaryNav = document.querySelector(".primary-nav");
  if (menuToggle && primaryNav) {
    const closeMenu = () => {
      primaryNav.classList.remove("is-open");
      menuToggle.setAttribute("aria-expanded", "false");
      menuToggle.setAttribute("aria-label", "메뉴 열기");
    };
    menuToggle.addEventListener("click", (event) => {
      event.stopPropagation();
      const isOpen = primaryNav.classList.toggle("is-open");
      menuToggle.setAttribute("aria-expanded", String(isOpen));
      menuToggle.setAttribute("aria-label", isOpen ? "메뉴 닫기" : "메뉴 열기");
    });
    document.addEventListener("click", (event) => {
      if (!primaryNav.contains(event.target) && event.target !== menuToggle) closeMenu();
    });
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape") closeMenu();
    });
  }

  const drawer = document.getElementById("chatDrawer");
  const launcher = document.querySelector(".chat-launcher");
  const closeButton = document.querySelector(".chat-close");
  const backdrop = document.querySelector(".chat-backdrop");
  if (!drawer || !launcher) return;

  const noticeLink = document.querySelector("[data-notice-popover]");
  const noticePopover = document.querySelector("#noticePopover");
  const noticeList = noticePopover?.querySelector(".notice-popover-list");
  const csrf = drawer.querySelector("[data-chat-csrf]")?.value;
  const currentUser = Number(drawer.dataset.userId);
  const updateNoticeCount = async () => {
    if (!noticeLink) return;
    try {
      const response = await fetch(noticeLink.dataset.noticeCount);
      if (!response.ok) return;
      const count = await response.json();
      const badge = noticeLink.querySelector(".community-notice-badge");
      if (badge) badge.textContent = count > 0 ? String(count) : "";
    } catch {
      // Keep the last count until the connection recovers.
    }
  };
  const renderNotices = async () => {
    if (!noticeList || !noticeLink) return;
    try {
      const response = await fetch(noticeLink.dataset.noticeRecent);
      if (!response.ok) throw new Error("notice request failed");
      const notices = await response.json();
      noticeList.replaceChildren();
      if (!notices.length) {
        const empty = document.createElement("p");
        empty.className = "notice-popover-empty";
        empty.textContent = "받은 알림이 없습니다.";
        noticeList.append(empty);
        return;
      }
      notices.forEach((notice) => {
        const item = document.createElement("a");
        item.className = `notice-popover-item${notice.seen ? "" : " is-unread"}`;
        item.href = notice.path || "/community/notices";
        const message = document.createElement("span");
        message.textContent = notice.message;
        const date = document.createElement("time");
        date.textContent = new Date(notice.createdAt).toLocaleString("ko-KR", { dateStyle: "short", timeStyle: "short" });
        item.append(message, date);
        noticeList.append(item);
      });
    } catch {
      if (noticeList) noticeList.innerHTML = '<p class="notice-popover-empty">알림을 불러오지 못했습니다.</p>';
    }
  };
  const closeNoticePopover = () => {
    if (!noticePopover || !noticeLink) return;
    noticePopover.hidden = true;
    noticeLink.setAttribute("aria-expanded", "false");
  };
  noticeLink?.addEventListener("click", (event) => {
    event.preventDefault();
    event.stopPropagation();
    const open = noticePopover?.hidden ?? false;
    if (noticePopover) noticePopover.hidden = !open;
    noticeLink.setAttribute("aria-expanded", String(open));
    if (open) renderNotices();
  });
  noticePopover?.querySelector(".notice-popover-close")?.addEventListener("click", closeNoticePopover);
  document.addEventListener("click", (event) => {
    if (noticePopover && !noticePopover.contains(event.target) && event.target !== noticeLink) closeNoticePopover();
  });
  let refreshVersion = 0;
  async function refreshChat() {
    const panel = drawer.querySelector(".chat-room-panel.is-active");
    if (!panel || !drawer.classList.contains("is-open")) return;
    const version = ++refreshVersion;
    const list = panel.querySelector(".chat-message-list");
    try {
      const response = await fetch(panel.dataset.source);
      if (!response.ok) throw new Error("Unable to load messages.");
      const messages = await response.json();
      if (version !== refreshVersion || !panel.classList.contains("is-active") || !drawer.classList.contains("is-open")) return;
      const keepAtBottom = list.scrollHeight - list.scrollTop - list.clientHeight < 72;
      list.replaceChildren();
      if (!messages.length) {
        list.textContent = "첫 메시지를 보내 보세요.";
      }
      for (const message of messages) {
        const mine = message.senderId === currentUser;
        const bubble = document.createElement("div");
        bubble.className = mine ? "chat-message mine" : "chat-message theirs";
        const sender = document.createElement("strong");
        sender.textContent = message.announcement ? "공지 · " + message.sender : message.sender;
        bubble.append(sender);
        if (message.content) {
          const content = document.createElement("span");
          content.textContent = message.content;
          bubble.append(content);
        }
        if (message.attachment) {
          const attachment = document.createElement("a");
          attachment.href = panel.dataset.files + message.id;
          attachment.textContent = message.attachment;
          bubble.append(attachment);
        }
        const time = document.createElement("time");
        time.dateTime = message.sentAt;
        let readLabel = "";
        if (mine && panel.dataset.read) {
          readLabel = panel.dataset.group
            ? (message.readers ? " · 읽음 " + message.readers : " · 전송됨")
            : (message.read ? " · 읽음" : " · 전송됨");
        }
        time.textContent = message.sentAt.slice(5, 16).replace("T", " ") + readLabel;
        bubble.append(time);
        list.append(bubble);
      }
      if (keepAtBottom) list.scrollTop = list.scrollHeight;
      if (csrf && panel.dataset.read && messages.some((message) => message.senderId !== currentUser && !message.read)
          && document.visibilityState === "visible") {
        await fetch(panel.dataset.read, {
          method: "POST",
          headers: { "X-CSRF-TOKEN": csrf },
          body: new URLSearchParams({ through: String(messages.at(-1).id) }),
        });
      }
    } catch {
      if (version === refreshVersion) list.textContent = "메시지를 불러오지 못했습니다. 대화방을 다시 열어 주세요.";
    }
  }

  drawer.addEventListener("submit", async (event) => {
    const form = event.target.closest("[data-chat-attachment]");
    if (!form) return;
    event.preventDefault();
    const button = form.querySelector('button[type="submit"]');
    const status = form.nextElementSibling;
    const formData = new FormData(form);
    const file = formData.get("file");
    if (file?.size > 5 * 1024 * 1024) {
      status.textContent = "파일은 최대 5MB까지 첨부할 수 있습니다.";
      return;
    }
    if (!String(formData.get("content")).trim() && !file?.size) {
      status.textContent = "메시지 또는 첨부 파일을 선택해 주세요.";
      return;
    }
    status.textContent = "";
    button.disabled = true;
    try {
      const response = await fetch(form.action, { method: "POST", headers: { "X-CSRF-TOKEN": csrf }, body: formData });
      if (!response.ok || new URL(response.url).pathname.endsWith("/login")) throw new Error("Unable to send message.");
      form.reset();
      refreshChat();
    } catch {
      status.textContent = "전송하지 못했습니다. 입력과 로그인 상태를 확인해 주세요.";
    } finally {
      button.disabled = false;
    }
  });

  const categoryButtons = [...drawer.querySelectorAll("[data-chat-category]")];
  let roomButtons = [...drawer.querySelectorAll("[data-room-id]")];
  let roomPanels = [...drawer.querySelectorAll("[data-room-panel]")];
  const resizeHandle = drawer.querySelector(".chat-resize-handle");
  const firstRoomType = drawer.querySelector("[data-room-id]")?.dataset.roomType;
  let activeCategory = drawer.dataset.selectedType || firstRoomType || "COFFEE_CHAT";
  let activeRoom = drawer.dataset.selectedRoom || "";

  const setOpen = (open) => {
    drawer.classList.toggle("is-open", open);
    backdrop?.classList.toggle("is-open", open);
    launcher.setAttribute("aria-expanded", String(open));
    if (open) {
      showCategory(activeCategory);
      const messageList = drawer.querySelector(".chat-room-panel.is-active .chat-message-list");
      if (messageList) messageList.scrollTop = messageList.scrollHeight;
    }
  };

  const selectRoom = (roomId) => {
    activeRoom = String(roomId || "");
    roomButtons.forEach((button) => button.classList.toggle("is-active", button.dataset.roomId === activeRoom));
    roomPanels.forEach((panel) => panel.classList.toggle("is-active", panel.dataset.roomPanel === activeRoom));
    drawer.querySelector(".chat-placeholder")?.classList.toggle("is-hidden", Boolean(activeRoom));
    refreshChat();
    const messageList = drawer.querySelector(".chat-room-panel.is-active .chat-message-list");
    if (messageList) messageList.scrollTop = messageList.scrollHeight;
  };

  const showCategory = (category) => {
    activeCategory = category;
    categoryButtons.forEach((button) => {
      const active = button.dataset.chatCategory === category;
      button.classList.toggle("is-active", active);
      button.setAttribute("aria-selected", String(active));
    });
    const visibleRooms = roomButtons.filter((button) => {
      const visible = button.dataset.roomType === category;
      button.hidden = !visible;
      return visible;
    });
    const currentVisible = visibleRooms.some((button) => button.dataset.roomId === activeRoom);
    selectRoom(currentVisible ? activeRoom : (visibleRooms[0]?.dataset.roomId || ""));
  };

  let roomListVersion = 0;
  const syncRooms = async () => {
    const version = ++roomListVersion;
    try {
      const response = await fetch(drawer.dataset.drawerSource);
      if (!response.ok || response.redirected || version !== roomListVersion) return;
      const documentFragment = new DOMParser().parseFromString(await response.text(), "text/html");
      const fresh = documentFragment.getElementById("chatDrawer");
      if (!fresh || version !== roomListVersion) return;

      const freshButtons = [...fresh.querySelectorAll("[data-room-id]")];
      const freshPanels = [...fresh.querySelectorAll("[data-room-panel]")];
      const freshIds = new Set(freshButtons.map((button) => button.dataset.roomId));
      const previousIds = new Set(roomButtons.map((button) => button.dataset.roomId));
      for (const panel of roomPanels) {
        if (!freshIds.has(panel.dataset.roomPanel)) panel.remove();
      }
      for (const panel of freshPanels) {
        if (previousIds.has(panel.dataset.roomPanel)) continue;
        const returnTo = panel.querySelector('input[name="returnTo"]');
        if (returnTo) returnTo.value = window.location.pathname;
        drawer.querySelector(".chat-conversation-area").append(panel);
      }
      drawer.querySelector(".chat-room-list").replaceChildren(...freshButtons);
      roomButtons = freshButtons;
      roomPanels = [...drawer.querySelectorAll("[data-room-panel]")];
      const count = launcher.querySelector(".chat-room-count");
      if (count) count.textContent = String(roomButtons.length);
      const category = roomButtons.some((button) => button.dataset.roomType === activeCategory)
        ? activeCategory : (roomButtons[0]?.dataset.roomType || activeCategory);
      showCategory(category);
    } catch {
      // Keep the current rooms until the next connection or drawer open.
    }
  };

  const stream = noticeLink ? new EventSource(noticeLink.dataset.noticeEvents) : null;
  stream?.addEventListener("notice", updateNoticeCount);
  stream?.addEventListener("open", () => {
    updateNoticeCount();
    syncRooms();
  });
  stream?.addEventListener("chat", (event) => {
    if (event.data === activeRoom) refreshChat();
    if (!roomButtons.some((button) => button.dataset.roomId === event.data)) syncRooms();
  });
  updateNoticeCount();

  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") syncRooms();
  });
  launcher.addEventListener("click", () => {
    const open = !drawer.classList.contains("is-open");
    setOpen(open);
    if (open) syncRooms();
  });
  closeButton?.addEventListener("click", () => setOpen(false));
  backdrop?.addEventListener("click", () => setOpen(false));
  categoryButtons.forEach((button) => button.addEventListener("click", () => showCategory(button.dataset.chatCategory)));
  drawer.querySelector(".chat-room-list").addEventListener("click", (event) => {
    const button = event.target.closest("[data-room-id]");
    if (button) selectRoom(button.dataset.roomId);
  });
  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") return;
    if (profileModal?.isConnected) profileModal.remove();
    else setOpen(false);
  });

  const savedWidth = Number(localStorage.getItem("codemate.chatDrawerWidth"));
  if (savedWidth >= 360) drawer.style.width = `${Math.min(savedWidth, window.innerWidth - 20)}px`;
  if (resizeHandle) {
    resizeHandle.addEventListener("pointerdown", (event) => {
      if (window.innerWidth <= 760) return;
      event.preventDefault();
      resizeHandle.setPointerCapture(event.pointerId);
      const startX = event.clientX;
      const startWidth = drawer.getBoundingClientRect().width;
      const move = (moveEvent) => {
        const width = Math.max(360, Math.min(820, startWidth + startX - moveEvent.clientX));
        drawer.style.width = `${width}px`;
      };
      const finish = () => {
        localStorage.setItem("codemate.chatDrawerWidth", String(Math.round(drawer.getBoundingClientRect().width)));
        resizeHandle.removeEventListener("pointermove", move);
        resizeHandle.removeEventListener("pointerup", finish);
        resizeHandle.removeEventListener("pointercancel", finish);
      };
      resizeHandle.addEventListener("pointermove", move);
      resizeHandle.addEventListener("pointerup", finish);
      resizeHandle.addEventListener("pointercancel", finish);
    });
  }

  setOpen(drawer.classList.contains("is-open"));
});
