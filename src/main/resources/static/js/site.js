// Menu drop-downs: only one open at a time, and a click elsewhere closes it.
document.addEventListener('click', function (e) {
    document.querySelectorAll('details.nav-menu[open]').forEach(function (menu) {
        if (!menu.contains(e.target)) menu.open = false;
    });
});

document.getElementById('siteNavToggle').addEventListener('click', function () {
    var nav = document.getElementById('siteNav');
    var open = nav.classList.toggle('open');
    this.setAttribute('aria-expanded', open ? 'true' : 'false');
});

var signOutBtn = document.getElementById('siteSignOut');
if (signOutBtn) {
    signOutBtn.addEventListener('click', function (e) {
        e.preventDefault();
        fetch('/session/logout', { method: 'POST' }).then(function () { window.location.href = '/'; });
    });
}

var bellBtn = document.getElementById('siteBellBtn');
if (bellBtn) {
    var bellDot = document.getElementById('siteBellDot');
    var bellDropdown = document.getElementById('siteBellDropdown');
    var bellList = document.getElementById('siteBellList');
    var bellEmpty = document.getElementById('siteBellEmpty');

    function escapeHtml(s) {
        return String(s).replace(/[&<>"']/g, function (c) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
        });
    }

    function refreshBell() {
        fetch('/notifications').then(function (r) { return r.json(); }).then(function (data) {
            bellDot.style.display = data.unread > 0 ? 'block' : 'none';
            bellList.innerHTML = '';
            bellEmpty.style.display = data.notifications.length === 0 ? 'block' : 'none';
            data.notifications.forEach(function (n) {
                var item = document.createElement('div');
                item.className = 'bell-item' + (n.unread ? ' unread' : '');
                var when = new Date(n.sentAt).toLocaleString();
                item.innerHTML = '<p><strong>VedicApp :</strong> ' + escapeHtml(n.body) + '</p><time>' + escapeHtml(when) + '</time>';
                bellList.appendChild(item);
            });
        }).catch(function () {});
    }

    refreshBell();
    setInterval(refreshBell, 60000);

    bellBtn.addEventListener('click', function (e) {
        e.stopPropagation();
        var open = bellDropdown.classList.contains('open');
        bellDropdown.classList.toggle('open', !open);
        if (!open) {
            fetch('/notifications/seen', { method: 'POST' }).then(refreshBell);
        }
    });
    document.addEventListener('click', function (e) {
        if (!bellDropdown.contains(e.target) && e.target !== bellBtn) { bellDropdown.classList.remove('open'); }
    });

    var bellClearBtn = document.getElementById('siteBellClear');
    if (bellClearBtn) {
        bellClearBtn.addEventListener('click', function (e) {
            e.stopPropagation();
            fetch('/notifications/clear', { method: 'POST' }).then(function () {
                bellDropdown.classList.remove('open');
                refreshBell();
            });
        });
    }
}

// Profile avatar dropdown: Sign in/Sign up when signed out, or the "Update photo"/Sign out menu when in.
var profileBtn = document.getElementById('siteProfileBtn');
if (profileBtn) {
    var profileDropdown = document.getElementById('siteProfileDropdown');
    profileBtn.addEventListener('click', function (e) {
        e.stopPropagation();
        profileDropdown.classList.toggle('open');
    });
    document.addEventListener('click', function (e) {
        if (!profileDropdown.contains(e.target) && e.target !== profileBtn) { profileDropdown.classList.remove('open'); }
    });
}

// Profile photo upload: pick a file, then rotate/pan/zoom it on a canvas before saving — all client-side,
// no cropper library. The canvas is always exported at a small fixed size, so the result is reliably
// under the 1 MB limit without needing to inspect the original file's dimensions.
var profileFileInput = document.getElementById('siteProfileFileInput');
if (profileFileInput) {
    var cropModal = document.getElementById('profileImageModal');
    var cropCanvas = document.getElementById('profileCropCanvas');
    var cropCtx = cropCanvas.getContext('2d');
    var cropError = document.getElementById('profileModalError');
    var zoomSlider = document.getElementById('profileZoom');
    var cropImg = null;
    var rotation = 0, offsetX = 0, offsetY = 0, zoom = 1;
    var CANVAS_SIZE = 280;
    var MAX_BYTES = 1000000;

    function drawCrop() {
        // A filled background, not just clearRect: JPEG has no transparency, so any edge the photo doesn't
        // quite cover (dragged off-centre, odd aspect ratio) would otherwise export as solid black.
        cropCtx.fillStyle = '#fff';
        cropCtx.fillRect(0, 0, CANVAS_SIZE, CANVAS_SIZE);
        if (!cropImg) return;
        cropCtx.save();
        cropCtx.translate(CANVAS_SIZE / 2 + offsetX, CANVAS_SIZE / 2 + offsetY);
        cropCtx.rotate(rotation * Math.PI / 180);
        var baseScale = Math.max(CANVAS_SIZE / cropImg.width, CANVAS_SIZE / cropImg.height);
        var s = baseScale * zoom;
        cropCtx.drawImage(cropImg, -cropImg.width * s / 2, -cropImg.height * s / 2, cropImg.width * s, cropImg.height * s);
        cropCtx.restore();
    }

    function resetCropState() {
        rotation = 0; offsetX = 0; offsetY = 0; zoom = 1;
        zoomSlider.value = 1;
        cropError.style.display = 'none';
    }

    profileFileInput.addEventListener('change', function () {
        var file = profileFileInput.files && profileFileInput.files[0];
        if (!file) return;
        var reader = new FileReader();
        reader.onload = function (e) {
            var img = new Image();
            img.onload = function () {
                cropImg = img;
                resetCropState();
                drawCrop();
                cropModal.classList.add('open');
            };
            img.src = e.target.result;
        };
        reader.readAsDataURL(file);
        profileFileInput.value = '';
    });

    document.getElementById('profileRotateLeft').addEventListener('click', function () { rotation -= 90; drawCrop(); });
    document.getElementById('profileRotateRight').addEventListener('click', function () { rotation += 90; drawCrop(); });
    zoomSlider.addEventListener('input', function () { zoom = parseFloat(zoomSlider.value); drawCrop(); });

    var dragging = false, dragStartX = 0, dragStartY = 0, dragOffX = 0, dragOffY = 0;
    cropCanvas.addEventListener('pointerdown', function (e) {
        dragging = true; dragStartX = e.clientX; dragStartY = e.clientY; dragOffX = offsetX; dragOffY = offsetY;
        cropCanvas.setPointerCapture(e.pointerId);
    });
    cropCanvas.addEventListener('pointermove', function (e) {
        if (!dragging) return;
        offsetX = dragOffX + (e.clientX - dragStartX);
        offsetY = dragOffY + (e.clientY - dragStartY);
        drawCrop();
    });
    cropCanvas.addEventListener('pointerup', function () { dragging = false; });

    document.getElementById('profileModalCancel').addEventListener('click', function () {
        cropModal.classList.remove('open');
    });
    cropModal.addEventListener('click', function (e) { if (e.target === cropModal) { cropModal.classList.remove('open'); } });

    function exportUnder1MB(quality, done) {
        cropCanvas.toBlob(function (blob) {
            if (!blob) { done(null); return; }
            if (blob.size <= MAX_BYTES || quality <= 0.4) { done(blob); return; }
            exportUnder1MB(quality - 0.1, done);
        }, 'image/jpeg', quality);
    }

    document.getElementById('profileModalSave').addEventListener('click', function () {
        if (!cropImg) return;
        cropError.style.display = 'none';
        exportUnder1MB(0.92, function (blob) {
            if (!blob || blob.size > MAX_BYTES) {
                cropError.textContent = 'Could not get this under 1 MB — try a simpler photo.';
                cropError.style.display = 'block';
                return;
            }
            var form = new FormData();
            form.append('file', blob, 'profile.jpg');
            fetch('/profile/image', { method: 'POST', body: form }).then(function (r) {
                // An ended sign-in (for example after a server update) redirects to /login, which fetch follows
                // and reports as 200 OK, so a redirect means nothing was saved.
                if (r.redirected || r.status === 401 || r.status === 403) throw new Error('signed out');
                if (!r.ok) throw new Error('upload failed');
                cropModal.classList.remove('open');
                var avatar = document.getElementById('siteProfileAvatar');
                var fallback = document.getElementById('siteProfileDefault');
                if (avatar) {
                    avatar.style.display = '';
                    if (fallback) fallback.style.display = 'none';
                    avatar.src = '/profile/image/me?t=' + Date.now();
                }
            }).catch(function (err) {
                cropError.textContent = err.message === 'signed out'
                    ? 'You have been signed out. Please sign in again, then save the photo.'
                    : 'Could not save the photo — try again.';
                cropError.style.display = 'block';
            });
        });
    });
}

var lockModal = document.getElementById('siteLockModal');
if (lockModal) {
    document.querySelectorAll('[data-locked="true"]').forEach(function (card) {
        card.addEventListener('click', function () {
            lockModal.classList.add('open');
        });
    });
    document.getElementById('siteLockModalClose').addEventListener('click', function () {
        lockModal.classList.remove('open');
    });
    lockModal.addEventListener('click', function (e) {
        if (e.target === lockModal) { lockModal.classList.remove('open'); }
    });
}

// Ripple: every click on a button-like element spawns a span sized to it at the click point; the CSS
// keyframe (btn-ripple-anim) does the actual expand-and-fade, this just creates and removes the element.
var RIPPLE_SELECTOR = '.btn-accent-lg, .btn-ghost-lg, .btn-accent-sm, .btn-ghost-sm, .btn-accent, ' +
    '.btn-ghost, .btn-danger, .btn-download-icon, .btn-download-sm, button[type="submit"], .auth-tab, .site-nav a';
document.addEventListener('click', function (e) {
    var btn = e.target.closest(RIPPLE_SELECTOR);
    if (!btn) return;
    var rect = btn.getBoundingClientRect();
    var size = Math.max(rect.width, rect.height);
    var ripple = document.createElement('span');
    ripple.className = 'btn-ripple';
    ripple.style.width = ripple.style.height = size + 'px';
    ripple.style.left = (e.clientX - rect.left - size / 2) + 'px';
    ripple.style.top = (e.clientY - rect.top - size / 2) + 'px';
    btn.appendChild(ripple);
    setTimeout(function () { ripple.remove(); }, 650);
});

// Loading state: a native form POST navigates away almost immediately, so this is a brief visual flash
// rather than a real wait — but it still beats a submit button that looks inert while the click lands.
document.addEventListener('submit', function (e) {
    var btn = e.target.querySelector('button[type="submit"]');
    if (btn) { btn.classList.add('btn-loading'); }
});
