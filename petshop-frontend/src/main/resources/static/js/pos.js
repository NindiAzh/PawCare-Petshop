(() => {
  "use strict";
  const method = document.getElementById("paymentMethod");
  if (!method) return;
  const cashField = document.querySelector("[data-cash-field]");
  const cash = document.getElementById("cashReceived");
  const fulfillment = document.getElementById("fulfillmentType");
  const delivery = document.querySelector("[data-delivery-address]");
  const save = document.querySelector("[data-save-order]");
  const total = document.querySelector("[data-pos-total]");
  const format = new Intl.NumberFormat("id-ID", {style:"currency", currency:"IDR"});
  function estimate() {
    let amount = 0;
    document.querySelectorAll("[data-order-item-row]").forEach(row => {
      const productId = row.querySelector("[data-item-product]")?.value;
      const quantity = Number(row.querySelector("[data-item-quantity]")?.value || 0);
      const option = Array.from(document.querySelectorAll("#order-products option")).find(o => o.value === productId);
      if (option && quantity > 0) amount += Number(option.dataset.price || 0) * quantity;
    });
    if (total) total.textContent = format.format(amount);
  }
  function update() {
    const isCash = method.value === "CASH";
    const draft = method.value === "DRAFT";
    if (cashField) cashField.hidden = !isCash;
    if (cash) { cash.required = isCash; cash.disabled = !isCash; }
    if (fulfillment) {
      if (!draft) fulfillment.value = "PICKUP";
      // Keep the selected PICKUP value submitted to form binding.
      fulfillment.querySelectorAll("option").forEach(option => { if (option.value !== "PICKUP") option.disabled = !draft; });
    }
    if (delivery && !draft) delivery.hidden = true;
    if (save) save.textContent = draft ? "Simpan draf" : isCash ? "Simpan pembayaran tunai" : "Buat pembayaran QRIS";
  }
  method.addEventListener("change", update);
  method.form?.addEventListener("input", estimate);
  method.form?.addEventListener("click", () => window.setTimeout(estimate, 0));
  update();
  estimate();
})();