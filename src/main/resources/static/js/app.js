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

  const drawer = document.getElementById("chatDrawer");
  const launcher = document.querySelector(".chat-launcher");
  const closeButton = document.querySelector(".chat-close");
  const backdrop = document.querySelector(".chat-backdrop");
  if (!drawer || !launcher) return;

  const categoryButtons = [...drawer.querySelectorAll("[data-chat-category]")];
  const roomButtons = [...drawer.querySelectorAll("[data-room-id]")];
  const roomPanels = [...drawer.querySelectorAll("[data-room-panel]")];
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

  launcher.addEventListener("click", () => setOpen(!drawer.classList.contains("is-open")));
  closeButton?.addEventListener("click", () => setOpen(false));
  backdrop?.addEventListener("click", () => setOpen(false));
  categoryButtons.forEach((button) => button.addEventListener("click", () => showCategory(button.dataset.chatCategory)));
  roomButtons.forEach((button) => button.addEventListener("click", () => selectRoom(button.dataset.roomId)));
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
