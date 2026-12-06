'use strict';

const map = L.map('map', {
    maxBounds: [[-85, -180], [85, 180]],
    maxBoundsViscosity: 1,
    zoomControl: true
}).setView([0, 0], 2);
map.attributionControl.setPrefix(false);
const tiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    noWrap: true,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
}).addTo(map);

const drawing = document.getElementById('drawing');
const button = document.getElementById('draw');
const help = document.getElementById('help');
const rectangle = L.rectangle([[0, 0], [0, 0]], {
    color: '#5953f0', weight: 3, fillOpacity: 0.22, interactive: false
});
let start = null;
let pointer = null;
let area = null;

function drawMode(enabled) {
    drawing.hidden = !enabled;
    button.textContent = enabled ? 'Move map' : 'Draw area';
    help.textContent = enabled ? 'Drag across the map to outline the area.'
        : area ? 'Area selected. Use Save offline map below.'
        : 'Move and zoom the map to find your area.';
}

button.addEventListener('click', () => drawMode(drawing.hidden));
tiles.on('tileerror', () => {
    if (!area && drawing.hidden) help.textContent = 'Could not load some map tiles.';
});

drawing.addEventListener('pointerdown', event => {
    if (pointer !== null) return;
    pointer = event.pointerId;
    start = map.mouseEventToContainerPoint(event);
    drawing.setPointerCapture(pointer);
});
drawing.addEventListener('pointermove', event => {
    if (event.pointerId !== pointer) return;
    if (!map.hasLayer(rectangle)) rectangle.addTo(map);
    rectangle.setBounds([map.containerPointToLatLng(start), map.mouseEventToLatLng(event)]);
});
drawing.addEventListener('pointerup', event => {
    if (event.pointerId !== pointer) return;
    const end = map.mouseEventToContainerPoint(event);
    pointer = null;
    if (Math.abs(end.x - start.x) < 8 || Math.abs(end.y - start.y) < 8) {
        restoreOutline();
        return;
    }
    const bounds = L.latLngBounds(map.containerPointToLatLng(start), map.containerPointToLatLng(end));
    area = [Math.max(-85, bounds.getSouth()), Math.max(-180, bounds.getWest()),
        Math.min(85, bounds.getNorth()), Math.min(180, bounds.getEast())];
    restoreOutline();
    drawMode(false);
});
drawing.addEventListener('pointercancel', event => {
    if (event.pointerId !== pointer) return;
    pointer = null;
    restoreOutline();
});

function restoreOutline() {
    if (!area) {
        rectangle.remove();
        return;
    }
    rectangle.setBounds([[area[0], area[1]], [area[2], area[3]]]).addTo(map);
}

window.fit3 = {
    focus(bounds, select) {
        const box = [[bounds[0], bounds[1]], [bounds[2], bounds[3]]];
        map.fitBounds(box, {padding: [30, 60], maxZoom: 15});
        if (select) {
            area = bounds;
            restoreOutline();
            drawMode(false);
        }
    },
    selection() { return area; }
};
