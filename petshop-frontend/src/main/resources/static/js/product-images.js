(function () {
    'use strict';

    const MAX_FILE_BYTES = 5 * 1024 * 1024;
    const IMAGE_EXTENSION = /\.(jpe?g|png)$/i;
    const IMAGE_TYPES = new Set(['image/jpeg', 'image/png']);

    document.querySelectorAll('[data-product-image]').forEach(function (image) {
        function showCategoryFallback() {
            image.hidden = true;
        }

        image.addEventListener('error', showCategoryFallback);

        image.addEventListener('load', function () {
            image.hidden = false;
        });

        if (image.complete && image.naturalWidth === 0) {
            showCategoryFallback();
        }
    });

    document.querySelectorAll('[data-product-image-upload]').forEach(function (field) {
        const input = field.querySelector('input[type="file"]');
        const form = input.form;
        const error = field.querySelector('#imageFile-error');
        const status = field.querySelector('[data-image-status]');
        const preview = field.querySelector('[data-image-preview]');
        const previewImage = field.querySelector('[data-image-preview-img]');
        const caption = field.querySelector('[data-image-preview-caption]');
        const cancelButton = field.querySelector('[data-image-cancel]');
        const selectionLostNote = field.querySelector('[data-image-selection-lost]');

        const originalSource = previewImage.getAttribute('src') || '';
        const originalAlt = previewImage.alt;

        let previewUrl = null;

        function releasePreviewUrl() {
            if (previewUrl !== null) {
                URL.revokeObjectURL(previewUrl);
                previewUrl = null;
            }
        }

        function setError(message) {
            error.textContent = message;
            error.hidden = !message;

            input.setAttribute(
                'aria-invalid',
                message ? 'true' : 'false'
            );

            input.setCustomValidity(message);
        }

        function selectionError(file) {
            if (!file) {
                return '';
            }

            if (!IMAGE_EXTENSION.test(file.name)
                    || (file.type && !IMAGE_TYPES.has(file.type))) {
                return 'Pilih gambar berformat JPG, JPEG, atau PNG.';
            }

            if (file.size === 0) {
                return 'Berkas gambar kosong. Pilih gambar lain.';
            }

            if (file.size > MAX_FILE_BYTES) {
                return 'Ukuran gambar melebihi 5 MB. Pilih gambar yang lebih kecil.';
            }

            return '';
        }

        function restoreOriginalPreview() {
            releasePreviewUrl();

            previewImage.alt = originalAlt;
            caption.textContent = 'Gambar saat ini.';

            if (originalSource) {
                previewImage.src = originalSource;
                preview.hidden = false;
            } else {
                previewImage.removeAttribute('src');
                preview.hidden = true;
            }
        }

        function resetSelection() {
            input.value = '';

            setError('');
            restoreOriginalPreview();

            cancelButton.hidden = true;

            status.textContent = originalSource
                ? 'Tidak ada berkas baru dipilih. Gambar saat ini tetap digunakan.'
                : 'Tidak ada gambar yang dipilih.';
        }

        function renderSelection() {
            const file = input.files && input.files[0];

            restoreOriginalPreview();
            setError('');

            cancelButton.hidden = !file;
            status.textContent = '';

            if (!file) {
                return;
            }

            if (selectionLostNote) {
                selectionLostNote.hidden = true;
            }

            const message = selectionError(file);

            if (message) {
                setError(message);
                return;
            }

            status.textContent = 'Berkas dipilih: ' + file.name + '.';

            try {
                previewUrl = URL.createObjectURL(file);

                previewImage.src = previewUrl;
                previewImage.alt = 'Pratinjau gambar produk yang dipilih';

                caption.textContent =
                    'Pratinjau gambar baru. Gambar disimpan saat formulir dikirim.';

                preview.hidden = false;

            } catch (error) {
                status.textContent =
                    'Berkas dipilih: ' + file.name + '. Pratinjau belum tersedia.';
            }
        }

        previewImage.addEventListener('error', function () {
            preview.hidden = true;

            status.textContent = previewUrl
                ? 'Pratinjau tidak dapat ditampilkan. Periksa berkas atau pilih gambar lain.'
                : 'Gambar saat ini tidak dapat ditampilkan. Pilih berkas baru jika ingin menggantinya.';
        });

        if (originalSource
                && previewImage.complete
                && previewImage.naturalWidth === 0) {

            preview.hidden = true;

            status.textContent =
                'Gambar saat ini tidak dapat ditampilkan. Pilih berkas baru jika ingin menggantinya.';
        }

        input.addEventListener('change', renderSelection);

        cancelButton.addEventListener('click', function () {
            resetSelection();
            input.focus();
        });

        form.addEventListener('submit', function (event) {
            const message = selectionError(input.files && input.files[0]);

            if (message) {
                event.preventDefault();
                setError(message);
                input.focus();
            }
        });

        form.addEventListener('reset', function (event) {
            window.setTimeout(function () {
                if (!event.defaultPrevented) {
                    resetSelection();
                }
            }, 0);
        });

        window.addEventListener('pagehide', releasePreviewUrl);

        window.addEventListener('pageshow', function (event) {
            if (event.persisted) {
                renderSelection();
            }
        });
    });
}());