(() => {
  "use strict";
  document.querySelectorAll("[data-payment-panel]").forEach(panel => {
    if (panel.dataset.status !== "PENDING") return;
    const counter = panel.querySelector("[data-payment-countdown]");
    const button = panel.querySelector("[data-pay-button]");
    const message = panel.querySelector("[data-payment-message]");
    const expires = Date.parse(panel.dataset.expiresAt);
    let serverTime = Date.parse(panel.dataset.serverNow);
    let measuredAt = performance.now();
    let busy = false;
    let terminal = false;
    let expiryChecked = false;
    const tick = () => {
      if (!Number.isFinite(expires) || !Number.isFinite(serverTime)) {
        if (button) button.disabled = true;
        if (counter) counter.textContent = "Waktu belum tersedia";
        return;
      }
      const remaining = Math.max(0, expires - (serverTime + performance.now() - measuredAt));
      const seconds = Math.ceil(remaining / 1000);
      if (counter) counter.textContent = `${String(Math.floor(seconds / 60)).padStart(2,"0")}:${String(seconds % 60).padStart(2,"0")}`;
      if (remaining <= 0) {
        if (button) button.disabled = true;
        if (message) message.textContent = "Batas waktu tercapai. Memeriksa status pembayaran…";
        if (!expiryChecked) { expiryChecked = true; refresh(); }
      }
    };
    const refresh = async () => {
      if (busy || terminal) return;
      busy = true;
      try {
        const response = await fetch(panel.dataset.statusUrl, {headers: {Accept:"application/json"}, cache:"no-store", credentials:"same-origin"});
        if (!response.ok) throw new Error("status");
        const payment = await response.json();
        if (!payment || typeof payment.status !== "string" || !Number.isFinite(Date.parse(payment.serverNow))) throw new Error("data");
        serverTime = Date.parse(payment.serverNow);
        measuredAt = performance.now();
        if (payment.status !== "PENDING" || payment.paymentNumber !== panel.dataset.paymentNumber) {
          terminal = true;
          if (button) button.disabled = true;
          window.location.reload();
          return;
        }
        if (message && serverTime < expires) message.textContent = "Status pembayaran diperbarui otomatis.";
        tick();
      } catch (_) {
        if (message) message.textContent = "Status belum dapat diperbarui. Periksa koneksi lalu muat ulang halaman; batas waktu tetap berlaku.";
      } finally { busy = false; }
    };
    tick();
    const clock = window.setInterval(() => { if (terminal) clearInterval(clock); else tick(); }, 250);
    const poll = window.setInterval(() => { if (terminal) clearInterval(poll); else refresh(); }, 5000);
    refresh();
    panel.querySelector("[data-payment-form]")?.addEventListener("submit", () => {
      if (button) { button.disabled = true; button.textContent = "Memproses pembayaran…"; }
    });
  });
})();