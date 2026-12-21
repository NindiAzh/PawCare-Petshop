(function () {
    'use strict';

    const fulfillment = document.getElementById('fulfillmentType');

    if (fulfillment) {
        const address = document.getElementById('deliveryAddress');
        const addressField = document.querySelector('[data-delivery-address]');

        const updateFulfillment = function () {
            const delivery = fulfillment.value === 'DELIVERY';

            if (addressField) {
                addressField.hidden = !delivery;
            }

            if (address) {
                address.required = delivery;
                address.disabled = !delivery;
            }

            document.querySelectorAll('[data-fulfillment-only]')
                .forEach(function (element) {
                    element.hidden =
                        element.dataset.fulfillmentOnly !== fulfillment.value;
                });
        };

        fulfillment.addEventListener('change', updateFulfillment);
        updateFulfillment();
    }

    const rows = Array.from(
        document.querySelectorAll('[data-order-item-row]')
    );

    const addItem = document.querySelector('[data-add-order-item]');

    if (rows.length && addItem) {
        const productInput = function (row) {
            return row.querySelector('[data-item-product]');
        };

        const quantityInput = function (row) {
            return row.querySelector('[data-item-quantity]');
        };

        const updateAddButton = function () {
            addItem.hidden = !rows.some(function (row) {
                return row.hidden;
            });
        };

        rows.forEach(function (row, index) {
            const product = productInput(row);
            const quantity = quantityInput(row);

            const hasEnteredQuantity =
                quantity
                && quantity.value !== ''
                && quantity.value !== '1';

            row.hidden =
                index > 0
                && product
                && !product.value
                && !hasEnteredQuantity
                && row.dataset.hasErrors !== 'true';

            const remove = row.querySelector('[data-remove-order-item]');

            if (!remove) {
                return;
            }

            remove.hidden = false;

            remove.addEventListener('click', function () {
                if (product) {
                    product.value = '';
                }

                if (quantity) {
                    quantity.value = '1';
                }

                const anotherVisible = rows.some(function (other) {
                    return other !== row && !other.hidden;
                });

                row.hidden = anotherVisible;
                updateAddButton();

                if (anotherVisible) {
                    addItem.focus();
                } else if (product) {
                    product.focus();
                }
            });
        });

        addItem.addEventListener('click', function () {
            const next = rows.find(function (row) {
                return row.hidden;
            });

            if (!next) {
                return;
            }

            next.hidden = false;
            updateAddButton();

            const input = productInput(next);

            if (input) {
                input.focus();
            }
        });

        updateAddButton();
    }

    const dialog = document.getElementById('order-delete-dialog');

    if (!dialog || typeof dialog.showModal !== 'function') {
        return;
    }

    const form = dialog.querySelector('[data-order-delete-form]');
    const number = dialog.querySelector('[data-delete-order-number]');
    const confirm = dialog.querySelector('[data-confirm-order-delete]');
    const cancel = dialog.querySelector('[data-close-order-dialog]');

    if (!form || !number || !confirm || !cancel) {
        return;
    }

    let trigger = null;

    document.querySelectorAll('[data-order-delete]')
        .forEach(function (button) {
            button.hidden = false;

            button.addEventListener('click', function () {
                if (!button.dataset.url) {
                    return;
                }

                const url = new URL(
                    button.dataset.url,
                    window.location.href
                );

                if (url.origin !== window.location.origin
                        || !/\/admin\/orders\/delete\/[1-9][0-9]*$/
                            .test(url.pathname)) {
                    return;
                }

                trigger = button;
                form.action = url.href;
                number.textContent = button.dataset.number || '';

                confirm.disabled = false;
                confirm.textContent = 'Hapus pesanan';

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