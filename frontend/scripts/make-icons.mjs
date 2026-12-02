// Draws the Desconfia icon (a white shield with "!" on blue) into the PNGs of the PWA, with no dependencies.
// Run from frontend/: node scripts/make-icons.mjs
import { mkdirSync, writeFileSync } from 'node:fs';
import { deflateSync } from 'node:zlib';

const BLUE = [0x00, 0x57, 0xb8];
const WHITE = [0xff, 0xff, 0xff];
const SAMPLES = 4; // 4x4 samples per pixel: smooth edges

// Shapes in a 0..1 box
const SHIELD = [
  [0.5, 0.16],
  [0.78, 0.26],
  [0.78, 0.47],
  [0.765, 0.575],
  [0.725, 0.66],
  [0.655, 0.74],
  [0.5, 0.85],
  [0.345, 0.74],
  [0.275, 0.66],
  [0.235, 0.575],
  [0.22, 0.47],
  [0.22, 0.26],
];
const BAR = { left: 0.463, right: 0.537, top: 0.32, bottom: 0.585, radius: 0.037 };
const DOT = { x: 0.5, y: 0.675, radius: 0.043 };
const CORNER = 0.22;

function insidePolygon(x, y, points) {
  let inside = false;
  for (let i = 0, j = points.length - 1; i < points.length; j = i++) {
    const [xi, yi] = points[i];
    const [xj, yj] = points[j];
    if (yi > y !== yj > y && x < ((xj - xi) * (y - yi)) / (yj - yi) + xi) {
      inside = !inside;
    }
  }
  return inside;
}

function insideRoundRect(x, y, { left, right, top, bottom, radius }) {
  if (x < left || x > right || y < top || y > bottom) {
    return false;
  }
  const cx = Math.min(Math.max(x, left + radius), right - radius);
  const cy = Math.min(Math.max(y, top + radius), bottom - radius);
  return (x - cx) ** 2 + (y - cy) ** 2 <= radius ** 2;
}

function insideCircle(x, y, { x: cx, y: cy, radius }) {
  return (x - cx) ** 2 + (y - cy) ** 2 <= radius ** 2;
}

/** The color at a point, or null outside the icon. "maskable" fills the square and shrinks the shield. */
function colorAt(x, y, maskable) {
  const scale = maskable ? 0.78 : 1;
  const sx = (x - 0.5) / scale + 0.5;
  const sy = (y - 0.5) / scale + 0.5;
  const background =
    maskable || insideRoundRect(x, y, { left: 0, right: 1, top: 0, bottom: 1, radius: CORNER });
  if (!background) {
    return null;
  }
  const mark = insideRoundRect(sx, sy, BAR) || insideCircle(sx, sy, DOT);
  return insidePolygon(sx, sy, SHIELD) && !mark ? WHITE : BLUE;
}

function draw(size, maskable) {
  const rgba = Buffer.alloc(size * size * 4);
  for (let py = 0; py < size; py++) {
    for (let px = 0; px < size; px++) {
      let r = 0;
      let g = 0;
      let b = 0;
      let covered = 0;
      for (let sy = 0; sy < SAMPLES; sy++) {
        for (let sx = 0; sx < SAMPLES; sx++) {
          const color = colorAt((px + (sx + 0.5) / SAMPLES) / size, (py + (sy + 0.5) / SAMPLES) / size, maskable);
          if (color) {
            r += color[0];
            g += color[1];
            b += color[2];
            covered++;
          }
        }
      }
      const at = (py * size + px) * 4;
      if (covered > 0) {
        rgba[at] = Math.round(r / covered);
        rgba[at + 1] = Math.round(g / covered);
        rgba[at + 2] = Math.round(b / covered);
        rgba[at + 3] = Math.round((covered / (SAMPLES * SAMPLES)) * 255);
      }
    }
  }
  return rgba;
}

const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) {
    c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  }
  return c >>> 0;
});

function crc32(buffer) {
  let crc = 0xffffffff;
  for (const byte of buffer) {
    crc = CRC_TABLE[(crc ^ byte) & 0xff] ^ (crc >>> 8);
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
  const length = Buffer.alloc(4);
  length.writeUInt32BE(data.length);
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(body));
  return Buffer.concat([length, body, crc]);
}

function png(size, rgba) {
  const header = Buffer.alloc(13);
  header.writeUInt32BE(size, 0);
  header.writeUInt32BE(size, 4);
  header[8] = 8; // bits per channel
  header[9] = 6; // RGBA
  const rows = Buffer.alloc((size * 4 + 1) * size);
  for (let y = 0; y < size; y++) {
    rows[y * (size * 4 + 1)] = 0; // no filter
    rgba.copy(rows, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4);
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(rows, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

const ICONS = [
  { file: 'icon-32.png', size: 32, maskable: false },
  { file: 'icon-192.png', size: 192, maskable: false },
  { file: 'icon-512.png', size: 512, maskable: false },
  { file: 'maskable-192.png', size: 192, maskable: true },
  { file: 'maskable-512.png', size: 512, maskable: true },
  { file: 'apple-touch-icon.png', size: 180, maskable: true },
];

mkdirSync('public/icons', { recursive: true });
for (const icon of ICONS) {
  writeFileSync(`public/icons/${icon.file}`, png(icon.size, draw(icon.size, icon.maskable)));
  console.log(`public/icons/${icon.file}`);
}
