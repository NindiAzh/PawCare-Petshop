(() => {
  "use strict";
  const form = document.querySelector("[data-booking-calendar]");
  if (!form) return;
  const date = form.querySelector("#bookingDate");
  const select = form.querySelector("#slotCode");
  const helper = form.querySelector("#slots-help");
  const submit = form.querySelector('[name="action"][value="book"]');
  const check = form.querySelector('[name="action"][value="slots"]');
  if (!date || !select) return;
  if (check) check.hidden = true;
  let sequence = 0;
  let request;
  const label = {HELD:"Menunggu pembayaran",BOOKED:"Penuh",CLOSED:"Ditutup admin",PAST:"Sudah lewat"};
  const update = async () => {
    const mine = ++sequence;
    request?.abort();
    request = new AbortController();
    const previous = select.value;
    select.replaceChildren(new Option("Memuat jam tersedia…", ""));
    select.disabled = true;
    if (submit) submit.disabled = true;
    helper.textContent = "Memeriksa ketersediaan jadwal…";
    if (!date.value || !date.validity.valid) { helper.textContent = "Pilih tanggal yang valid terlebih dahulu."; return; }
    try {
      const url = new URL(form.dataset.slotsUrl, window.location.origin);
      url.searchParams.set("date", date.value);
      const response = await fetch(url, {signal:request.signal,headers:{Accept:"application/json"},cache:"no-store",credentials:"same-origin"});
      if (!response.ok) throw new Error("slots");
      const data = await response.json();
      if (mine !== sequence) return;
      if (!Array.isArray(data.slots) || data.date !== date.value) throw new Error("data");
      select.replaceChildren(new Option("Pilih jam grooming", ""));
      let available = 0;
      data.slots.forEach(slot => {
        const ok = slot.available === true;
        const option = new Option(`${slot.label} WIB${ok ? " — Tersedia" : ` — ${label[slot.reason] || "Tidak tersedia"}`}`, slot.slotCode);
        option.disabled = !ok;
        option.selected = ok && slot.slotCode === previous;
        select.add(option);
        if (ok) available++;
      });
      select.disabled = available === 0;
      helper.textContent = available ? `${available} jam tersedia pada tanggal ini. Pilih jam lalu lanjutkan pembayaran untuk memastikan slot.` : "Tidak ada jam tersedia pada tanggal ini. Pilih tanggal lain.";
      if (submit) submit.disabled = available === 0 || form.dataset.blocked === "true";
    } catch (error) {
      if (error.name === "AbortError" || mine !== sequence) return;
      select.replaceChildren(new Option("Jadwal belum dapat dimuat", ""));
      helper.textContent ="Jadwal gagal dimuat. Pilih tanggal lain lalu pilih kembali tanggal yang diinginkan, atau muat ulang halaman.";
      if (check) check.hidden = false;
    }
  };
  date.addEventListener("change", update);
  update();
})();