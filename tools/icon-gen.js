// Renders the launcher icon PNGs (no external deps; raw PNG encoder + tiny SDF rasteriser).
const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const TABLE = (() => {
    const t = new Uint32Array(256);
    for (let n = 0; n < 256; n++) {
        let c = n;
        for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
        t[n] = c >>> 0;
    }
    return t;
})();

function crc32(buf) {
    let c = 0xffffffff;
    for (let i = 0; i < buf.length; i++) c = TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
    return (c ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
    const len = Buffer.alloc(4);
    len.writeUInt32BE(data.length, 0);
    const body = Buffer.concat([Buffer.from(type, "ascii"), data]);
    const crc = Buffer.alloc(4);
    crc.writeUInt32BE(crc32(body), 0);
    return Buffer.concat([len, body, crc]);
}

function encodePng(width, height, rgba) {
    const sig = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
    const ihdr = Buffer.alloc(13);
    ihdr.writeUInt32BE(width, 0);
    ihdr.writeUInt32BE(height, 4);
    ihdr[8] = 8;
    ihdr[9] = 6;
    const raw = Buffer.alloc((width * 4 + 1) * height);
    for (let y = 0; y < height; y++) {
        raw[y * (width * 4 + 1)] = 0;
        rgba.copy(raw, y * (width * 4 + 1) + 1, y * width * 4, (y + 1) * width * 4);
    }
    const idat = zlib.deflateSync(raw, { level: 9 });
    return Buffer.concat([sig, chunk("IHDR", ihdr), chunk("IDAT", idat), chunk("IEND", Buffer.alloc(0))]);
}

function mix(dst, i, r, g, b, a) {
    if (a <= 0) return;
    const ia = 1 - a;
    dst[i] = r * a + dst[i] * ia;
    dst[i + 1] = g * a + dst[i + 1] * ia;
    dst[i + 2] = b * a + dst[i + 2] * ia;
    dst[i + 3] = a + dst[i + 3] * ia;
}

function render(size, round) {
    const S = size;
    const out = new Float32Array(S * S * 4);
    const half = 0.345;
    const radius = 0.155;

    for (let y = 0; y < S; y++) {
        for (let x = 0; x < S; x++) {
            const i = (y * S + x) * 4;
            const u = (x + 0.5) / S;
            const v = (y + 0.5) / S;

            // Aurora backdrop.
            let r = 0.035, g = 0.045, b = 0.15;
            const w1 = Math.exp(-(((u - 0.12) ** 2 + (v - 0.02) ** 2) / 0.11));
            r += 0.14 * w1; g += 0.22 * w1; b += 0.85 * w1;
            const w2 = Math.exp(-(((u - 0.95) ** 2 + (v - 1.02) ** 2) / 0.14));
            r += 0.55 * w2; g += 0.10 * w2; b += 0.38 * w2;
            const w3 = Math.exp(-(((u - 0.85) ** 2 + (v - 0.05) ** 2) / 0.10));
            r += 0.10 * w3; g += 0.35 * w3; b += 0.55 * w3;
            out[i] = Math.min(1, r);
            out[i + 1] = Math.min(1, g);
            out[i + 2] = Math.min(1, b);
            out[i + 3] = 1;

            // Rounded-square SDF in pixels.
            const dx = Math.abs(u - 0.5) - (half - radius);
            const dy = Math.abs(v - 0.5) - (half - radius);
            const ax = Math.max(dx, 0);
            const ay = Math.max(dy, 0);
            const dist = Math.hypot(ax, ay) + Math.min(Math.max(dx, dy), 0) - radius;
            const sd = dist * S;
            const inside = Math.min(1, Math.max(0, 0.5 - sd));

            if (inside > 0) {
                const t = Math.min(1, Math.max(0, (v - 0.15) / 0.7));
                let alpha = 0.20 - 0.13 * t + 0.16 * t * t;
                const streak = Math.exp(-(((u + v - 1.02) / 0.16) ** 2)) * 0.10;
                alpha += streak;
                const hot = Math.exp(-(((u - 0.30) ** 2 + (v - 0.18) ** 2) / 0.012)) * 0.55;
                alpha += hot;
                const lift = Math.exp(-(((u - 0.5) ** 2) / 0.18 + ((v - 1.0) ** 2) / 0.012)) * 0.22;
                alpha += lift;
                mix(out, i, 1, 1, 1, Math.min(0.92, alpha) * inside);
            }

            // Rim.
            const edge = Math.abs(sd);
            if (edge < 1.6) {
                const k = 1 - edge / 1.6;
                const top = Math.max(0, 1 - v * 1.6);
                mix(out, i, 1, 1, 1, k * (0.45 + 0.5 * top));
            }

            // Bubbles.
            const b1 = Math.hypot(u - 0.66, v - 0.68) - 0.062;
            if (b1 < 0) {
                const a = Math.min(1, Math.max(0, 0.5 - b1 * S)) * inside;
                mix(out, i, 1, 1, 1, 0.10 * a);
                if (Math.abs(b1) < 1.2 / S) mix(out, i, 1, 1, 1, 0.25 * inside);
            }
            const b2 = Math.hypot(u - 0.735, v - 0.585) - 0.026;
            if (b2 < 0) {
                const a = Math.min(1, Math.max(0, 0.5 - b2 * S)) * inside;
                mix(out, i, 1, 1, 1, 0.14 * a);
            }

            if (round) {
                const d = Math.hypot(u - 0.5, v - 0.5) * S - S * 0.5;
                const cover = Math.min(1, Math.max(0, 0.5 - d));
                out[i + 3] *= cover;
            }
        }
    }

    const rgba = Buffer.alloc(S * S * 4);
    for (let p = 0; p < S * S; p++) {
        const a = out[p * 4 + 3];
        const inv = a > 0.0001 ? 1 / a : 0;
        rgba[p * 4] = Math.round(Math.min(1, out[p * 4] * inv) * 255);
        rgba[p * 4 + 1] = Math.round(Math.min(1, out[p * 4 + 1] * inv) * 255);
        rgba[p * 4 + 2] = Math.round(Math.min(1, out[p * 4 + 2] * inv) * 255);
        rgba[p * 4 + 3] = Math.round(Math.min(1, a) * 255);
    }
    return encodePng(S, S, rgba);
}

const res = path.resolve(__dirname, "..", "app", "src", "main", "res");
const buckets = [
    ["mipmap-mdpi", 48],
    ["mipmap-hdpi", 72],
    ["mipmap-xhdpi", 96],
    ["mipmap-xxhdpi", 144],
    ["mipmap-xxxhdpi", 192]
];

for (const [folder, size] of buckets) {
    const dir = path.join(res, folder);
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, "ic_launcher.png"), render(size, false));
    fs.writeFileSync(path.join(dir, "ic_launcher_round.png"), render(size, true));
    console.log(folder, size);
}

fs.mkdirSync(path.join(__dirname, "..", "docs"), { recursive: true });
fs.writeFileSync(path.join(__dirname, "..", "docs", "icon-512.png"), render(512, false));
console.log("docs/icon-512.png");
