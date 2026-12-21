(function () {
    'use strict';

    const dialog = document.getElementById('booking-delete-dialog');

    if (!dialog || typeof dialog.showModal !== 'function') {
        return;
    }

    const form = dialog.querySelector('[data-booking-delete-form]');
    const number = dialog.querySelector('[data-delete-booking-number]');
    const confirm = dialog.querySelector('[data-confirm-booking-delete]');
    const cancel = dialog.querySelector('[data-close-booking-dialog]');

    let trigger = null;

    document.querySelectorAll('[data-booking-delete]')
        .forEach(function (button) {
            button.hidden = false;

            button.addEventListener('click', function () {
                const url = new URL(
                    button.dataset.url,
                    window.location.href
                );

                if (url.origin !== window.location.origin) {
                    return;
                }

                trigger = button;
                form.action = url.href;
                number.textContent = button.dataset.number || '';

                confirm.disabled = false;
                confirm.textContent = 'Hapus booking';

                dialog.showModal();
                cancel.focus();
            });
        });

    cancel.addEventListener('click', function () {
        dialog.close();
    });

    dialog.addEventListener('close', function () {
        confirm.disabled = true;

        if (trigger && trigger.isConnected) {
            trigger.focus();
        }
    });

    form.addEventListener('submit', function () {
        confirm.disabled = true;
        confirm.textContent = 'Menghapus...';
    });
}());