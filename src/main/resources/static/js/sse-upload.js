/*
 * Dropzone upload that reports progress via server-sent events (see FileUploadStreamer).
 * Usage: initSseDropzone('#fileDropzone', { onAllDone: function() { location.reload(); } });
 * The dropzone element needs data-url and data-max-filesize (MB).
 */
function initSseDropzone(selector, options) {
    options = options || {};
    var csrfToken = $("meta[name='_csrf']").attr("content");
    var pendingUploads = 0;

    function updateProgressBar(file, progress) {
        if (!file.previewElement) {
            return;
        }
        var progressElement = file.previewElement.querySelector('.dz-progress');
        var progressBar = file.previewElement.querySelector("[data-dz-uploadprogress]");
        if (progressElement) {
            progressElement.style.opacity = '1';
            progressElement.style.display = 'block';
        }
        if (progressBar) {
            progressBar.style.width = progress + "%";
        }
    }

    function uploadDone() {
        pendingUploads--;
        if (pendingUploads === 0 && options.onAllDone) {
            setTimeout(options.onAllDone, 1000);
        }
    }

    async function uploadWithSSE(dropzoneFile, url) {
        var formData = new FormData();
        formData.append('file', dropzoneFile);

        try {
            var response = await fetch(url, {
                method: 'POST',
                headers: { 'X-CSRF-TOKEN': csrfToken },
                body: formData
            });

            if (!response.ok) {
                var errorText = await response.text();
                var errorMessage = 'Upload fejlede med status ' + response.status;
                try {
                    var errorJson = JSON.parse(errorText);
                    errorMessage = errorJson.error || errorJson.message || errorMessage;
                } catch (e) {
                    if (errorText) errorMessage = errorText;
                }
                throw new Error(errorMessage);
            }

            var reader = response.body.getReader();
            var decoder = new TextDecoder();
            var buffer = '';

            while (true) {
                var result = await reader.read();
                if (result.done) break;

                buffer += decoder.decode(result.value, { stream: true });
                var lines = buffer.split('\n');
                buffer = lines.pop(); // Keep incomplete line in buffer

                for (var line of lines) {
                    if (!line.startsWith('data:')) {
                        continue;
                    }

                    var data;
                    try {
                        data = JSON.parse(line.slice(5).trim());
                    } catch (parseError) {
                        continue; // not JSON
                    }

                    if (data.progress !== undefined) {
                        updateProgressBar(dropzoneFile, data.progress);
                    }

                    if (data.status === 'completed') {
                        updateProgressBar(dropzoneFile, 100);
                        dropzoneFile.previewElement.classList.remove('dz-processing');
                        dropzoneFile.previewElement.classList.add('dz-success');
                        toastr.success('Fil uploadet: ' + dropzoneFile.name);
                        uploadDone();
                        return;
                    }

                    if (data.error) {
                        throw new Error(data.error);
                    }
                }
            }
        } catch (error) {
            dropzoneFile.previewElement.classList.remove('dz-processing');
            dropzoneFile.previewElement.classList.add('dz-error');
            toastr.error('Upload fejlede: ' + error.message);
            uploadDone();
        }
    }

    var element = $(selector);
    return new Dropzone(selector, {
        url: element.data('url'),
        maxFilesize: element.data('max-filesize') || 500,
        autoProcessQueue: false, // We handle upload manually
        headers: { 'X-CSRF-TOKEN': csrfToken },
        init: function() {
            var dz = this;
            this.on("addedfile", function(file) {
                var maxSize = dz.options.maxFilesize * 1024 * 1024;
                if (file.size > maxSize) {
                    file.previewElement.classList.add('dz-error');
                    toastr.error('Filen er for stor. Maksimum: ' + dz.options.maxFilesize + ' MB');
                    return;
                }

                pendingUploads++;
                toastr.info('Uploader: ' + file.name);
                file.previewElement.classList.add('dz-processing');
                uploadWithSSE(file, dz.options.url);
            });
        }
    });
}
