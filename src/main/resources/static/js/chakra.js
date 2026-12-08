// The birth chakram as a tilted, thick 3D wheel, drawn in SVG. Same shape as the one in the Android app.
(function () {
    var NS = "http://www.w3.org/2000/svg";
    var W = 440, H = 400, R = W * 0.43, INNER = R * 0.34, THICK = R * 0.13, EYE = R * 3.6;

    document.querySelectorAll("[data-chakra]").forEach(function (box) {
        var data = JSON.parse(box.getAttribute("data-chakra"));
        var view = box.querySelector("[data-chakra-view]");
        var tabs = box.querySelector("[data-chakra-tabs]");
        var slider = box.querySelector("[data-chakra-tilt]");
        var which = 0, spin = 0, tilt = Number(slider.value), lastX = null;

        var svg = document.createElementNS(NS, "svg");
        svg.setAttribute("viewBox", "0 0 " + W + " " + H);
        svg.setAttribute("role", "img");
        view.appendChild(svg);

        // A point of the wheel (angle, distance from the centre, height) as it appears on the screen.
        function at(angle, r, z) {
            var a = angle * Math.PI / 180, lean = tilt * Math.PI / 180;
            var x = r * Math.cos(a), y = r * Math.sin(a);
            var screenY = y * Math.cos(lean) - z * Math.sin(lean);
            var near = EYE / (EYE - (y * Math.sin(lean) + z * Math.cos(lean)));
            return [W / 2 + x * near, H * 0.54 + screenY * near];
        }

        function add(tag, attributes, text) {
            var el = document.createElementNS(NS, tag);
            for (var key in attributes) el.setAttribute(key, attributes[key]);
            if (text !== undefined) el.textContent = text;
            svg.appendChild(el);
        }

        function band(from, to, r1, z1, r2, z2, cls) {
            var points = [], i;
            for (i = 0; i <= 8; i++) points.push(at(from + (to - from) * i / 8, r1, z1));
            for (i = 8; i >= 0; i--) points.push(at(from + (to - from) * i / 8, r2, z2));
            add("polygon", { points: points.map(function (p) { return p[0].toFixed(1) + "," + p[1].toFixed(1); }).join(" "), "class": cls });
        }

        function write(text, p, cls) {
            add("text", { x: p[0].toFixed(1), y: p[1].toFixed(1), "class": cls }, text);
        }

        function draw() {
            var chart = data.charts[which];
            svg.textContent = "";
            // A leaning wheel is shorter, so trim the empty space above and below it.
            var half = Math.min(H / 2, R * Math.cos(tilt * Math.PI / 180) * 1.1 + 70);
            svg.setAttribute("viewBox", "0 " + (H * 0.54 - half).toFixed(0) + " " + W + " " + (half * 2).toFixed(0));
            svg.setAttribute("aria-label", chart.title + " chart: " + chart.marks.map(function (m, s) {
                return m.length ? data.signs[s] + " " + m.join(" ") : "";
            }).filter(Boolean).join(", "));

            function middle(sign) { return 90 - ((sign - chart.asc + 12) % 12) * 30 + spin; }
            var farFirst = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11].sort(function (a, b) {
                return Math.sin(middle(a) * Math.PI / 180) - Math.sin(middle(b) * Math.PI / 180);
            });

            band(0, 360, R * 1.04, -THICK * 2.2, 0, -THICK * 2.2, "ck-shadow");
            farFirst.forEach(function (s) {
                var m = middle(s);
                band(m - 15, m + 15, R, 0, R, -THICK, s % 2 ? "ck-wall ck-wall-odd" : "ck-wall");
                band(m - 15, m + 15, INNER, 0, INNER, -THICK, "ck-wall ck-wall-in");
            });
            farFirst.forEach(function (s) {
                var m = middle(s);
                band(m - 15, m + 15, R, 0, INNER, 0, s === chart.asc ? "ck-face ck-asc" : (s % 2 ? "ck-face ck-face-odd" : "ck-face"));
            });
            farFirst.forEach(function (s) {
                var m = middle(s);
                write(data.signs[s], at(m, R * 0.84, 0), "ck-sign");
                var marks = (s === chart.asc ? [chart.label] : []).concat(chart.marks[s]);
                if (!marks.length) return;
                var foot = at(m, R * 0.6, 0), head = at(m, R * 0.6, R * 0.11);
                add("line", { x1: foot[0], y1: foot[1], x2: head[0], y2: head[1], "class": "ck-pin" });
                add("circle", { cx: foot[0], cy: foot[1], r: 2.5, "class": "ck-dot" });
                // Two names to a line keeps the stack low, so it does not cover the sign names behind it.
                var rows = [];
                for (var i = 0; i < marks.length; i += 2) rows.push(marks.slice(i, i + 2).join(" "));
                rows.reverse().forEach(function (row, i) { write(row, [head[0], head[1] - i * 15], "ck-mark"); });
            });
            write(chart.title.split(" ")[0], at(0, 0, 0), "ck-centre");
        }

        data.charts.forEach(function (chart, i) {
            var button = document.createElement("button");
            button.type = "button";
            button.className = "pc-btn" + (i === 0 ? " pc-primary" : "");
            button.textContent = chart.title;
            button.setAttribute("aria-pressed", String(i === 0));
            button.addEventListener("click", function () {
                which = i;
                spin = 0;
                Array.prototype.forEach.call(tabs.children, function (b, j) {
                    b.classList.toggle("pc-primary", j === i);
                    b.setAttribute("aria-pressed", String(j === i));
                });
                draw();
            });
            tabs.appendChild(button);
        });

        slider.addEventListener("input", function () { tilt = Number(slider.value); draw(); });
        svg.addEventListener("pointerdown", function (e) { lastX = e.clientX; svg.setPointerCapture(e.pointerId); });
        svg.addEventListener("pointermove", function (e) {
            if (lastX === null) return;
            spin -= (e.clientX - lastX) * 0.5;
            lastX = e.clientX;
            draw();
        });
        ["pointerup", "pointercancel"].forEach(function (type) { svg.addEventListener(type, function () { lastX = null; }); });
        draw();
    });

    // Print every period, then close again the ones that were closed.
    var closed = [];
    window.addEventListener("beforeprint", function () {
        closed = Array.prototype.slice.call(document.querySelectorAll("details.pc-period:not([open])"));
        closed.forEach(function (d) { d.open = true; });
    });
    window.addEventListener("afterprint", function () { closed.forEach(function (d) { d.open = false; }); });
    document.querySelectorAll("[data-print]").forEach(function (b) { b.addEventListener("click", function () { window.print(); }); });
})();
