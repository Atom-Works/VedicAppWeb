// Small helpers for the Panchang pages. Nothing here talks to the server.

// A date or month box that reloads the page as soon as a value is picked.
document.querySelectorAll('[data-goto]').forEach(function (input) {
    input.addEventListener('change', function () {
        if (input.value) window.location.href = input.getAttribute('data-goto') + input.value;
    });
});

// The city box: pick all the text on click, and fetch the city names the first time it is used.
document.querySelectorAll('[data-cities]').forEach(function (input) {
    var asked = false;
    input.addEventListener('focus', function () {
        input.select();
        if (asked) return;
        asked = true;
        fetch('/panchang/cities').then(function (r) { return r.json(); }).then(function (names) {
            var list = document.getElementById(input.getAttribute('list'));
            names.forEach(function (name) { list.appendChild(new Option(name, name)); });
        }).catch(function () { asked = false; });
    });
});

// A search box that hides the items which do not contain the typed words.
document.querySelectorAll('[data-filter]').forEach(function (box) {
    box.addEventListener('input', function () {
        var words = box.value.trim().toLowerCase();
        document.querySelectorAll(box.getAttribute('data-filter')).forEach(function (item) {
            item.hidden = words !== '' && item.textContent.toLowerCase().indexOf(words) === -1;
        });
    });
});

// "Customize": show, hide and reorder the cards, choose columns and spacing. Saved in this browser only.
(function () {
    var grid = document.getElementById('pcCards');
    var panel = document.getElementById('pcCustom');
    if (!grid || !panel) return;

    var KEY = 'vedic.panchang.layout';
    var page = grid.closest('.pc');
    var toggle = document.getElementById('pcCustomToggle');
    var list = document.getElementById('pcCustomList');
    var cols = document.getElementById('pcCols');
    var compact = document.getElementById('pcCompact');
    var defaults = Array.prototype.map.call(grid.children, function (c) { return c.getAttribute('data-card'); });

    function load() {
        try { return JSON.parse(localStorage.getItem(KEY)) || {}; } catch (e) { return {}; }
    }
    var state = load();

    function save() {
        try { localStorage.setItem(KEY, JSON.stringify(state)); } catch (e) { /* private window: keep for this visit */ }
    }
    function card(id) { return grid.querySelector('[data-card="' + id + '"]'); }

    // Saved order first (only cards that are on this page), then any card the saved order does not know.
    function order() {
        var saved = (state.order || []).filter(card);
        return saved.concat(defaults.filter(function (id) { return saved.indexOf(id) === -1; }));
    }
    function hidden() { return state.hidden || []; }

    function apply() {
        order().forEach(function (id) {
            var el = card(id);
            el.hidden = hidden().indexOf(id) !== -1;
            grid.appendChild(el);
        });
        grid.setAttribute('data-cols', state.cols || 'auto');
        page.classList.toggle('pc-compact', !!state.compact);
        cols.value = state.cols || 'auto';
        compact.checked = !!state.compact;
    }

    function arrow(label, symbol, disabled, onClick) {
        var b = document.createElement('button');
        b.type = 'button';
        b.className = 'pc-btn';
        b.textContent = symbol;
        b.setAttribute('aria-label', label);
        b.disabled = disabled;
        b.addEventListener('click', onClick);
        return b;
    }

    function draw() {
        list.textContent = '';
        var ids = order();
        ids.forEach(function (id, i) {
            var title = card(id).getAttribute('data-title');
            var row = document.createElement('div');
            row.className = 'pc-custom-row';

            var label = document.createElement('label');
            var box = document.createElement('input');
            box.type = 'checkbox';
            box.checked = hidden().indexOf(id) === -1;
            box.addEventListener('change', function () {
                state.hidden = hidden().filter(function (h) { return h !== id; });
                if (!box.checked) state.hidden.push(id);
                save(); apply();
            });
            label.appendChild(box);
            label.appendChild(document.createTextNode(title));
            row.appendChild(label);

            function move(by) {
                var next = ids.slice();
                next.splice(i, 1);
                next.splice(i + by, 0, id);
                state.order = next;
                save(); apply(); draw();
            }
            row.appendChild(arrow('Move ' + title + ' up', '↑', i === 0, function () { move(-1); }));
            row.appendChild(arrow('Move ' + title + ' down', '↓', i === ids.length - 1, function () { move(1); }));
            list.appendChild(row);
        });
    }

    toggle.addEventListener('click', function () {
        panel.hidden = !panel.hidden;
        toggle.setAttribute('aria-expanded', String(!panel.hidden));
        if (!panel.hidden) draw();
    });
    cols.addEventListener('change', function () { state.cols = cols.value; save(); apply(); });
    compact.addEventListener('change', function () { state.compact = compact.checked; save(); apply(); });
    document.getElementById('pcReset').addEventListener('click', function () {
        state = {};
        try { localStorage.removeItem(KEY); } catch (e) { /* nothing saved */ }
        // Cards that this visit's date does not have are simply not in the list.
        defaults.forEach(function (id) { grid.appendChild(card(id)); });
        apply(); draw();
    });

    apply();
})();
