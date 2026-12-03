import fs from 'node:fs/promises';
import path from 'node:path';
import sharp from 'sharp';
import { DEMO_LIBRARY_DIR } from '../config.js';

interface DemoSpec {
  filename: string;
  date: Date;
  width: number;
  height: number;
  palette: [string, string, string, string];
  motif: 'sunset' | 'coast' | 'mountain' | 'city' | 'cafe' | 'autumn' | 'night' | 'screenshot';
  label: string;
  blur?: number;
  shiftX?: number;
  isPng?: boolean;
}

function buildSceneSvg(spec: DemoSpec): string {
  const { width: w, height: h, palette, motif, label, shiftX = 0 } = spec;
  const [c1, c2, c3, c4] = palette;

  if (motif === 'screenshot') {
    return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
      <rect width="${w}" height="${h}" fill="#F4F5F7"/>
      <rect x="0" y="0" width="${w}" height="96" fill="#FFFFFF"/>
      <circle cx="54" cy="48" r="18" fill="${c1}"/>
      <rect x="92" y="34" width="220" height="16" rx="8" fill="#1F2937"/>
      <rect x="92" y="58" width="140" height="10" rx="5" fill="#9CA3AF"/>
      <rect x="44" y="132" width="${w - 88}" height="170" rx="22" fill="#FFFFFF" stroke="#E5E7EB" stroke-width="2"/>
      <rect x="76" y="166" width="${w - 190}" height="18" rx="9" fill="#374151"/>
      <rect x="76" y="200" width="${w - 260}" height="14" rx="7" fill="#9CA3AF"/>
      <rect x="76" y="230" width="${w - 220}" height="14" rx="7" fill="#D1D5DB"/>
      <rect x="44" y="330" width="${w - 88}" height="240" rx="22" fill="${c2}" opacity="0.18"/>
      <rect x="76" y="368" width="260" height="22" rx="11" fill="${c1}"/>
      <rect x="76" y="408" width="${w - 180}" height="14" rx="7" fill="#4B5563"/>
      <rect x="76" y="438" width="${w - 240}" height="14" rx="7" fill="#6B7280"/>
      <rect x="76" y="480" width="160" height="44" rx="22" fill="${c1}"/>
      <text x="60" y="${h - 46}" font-family="sans-serif" font-size="22" fill="#6B7280">${label}</text>
    </svg>`;
  }

  const sunX = Math.round(w * 0.68) + shiftX;
  const sunY = Math.round(h * 0.34);

  let foreground = '';
  if (motif === 'sunset' || motif === 'mountain') {
    foreground = `
      <circle cx="${sunX}" cy="${sunY}" r="${Math.round(w * 0.11)}" fill="${c3}" opacity="0.92"/>
      <path d="M0 ${h * 0.68} Q ${w * 0.25 + shiftX} ${h * 0.44} ${w * 0.52 + shiftX} ${h * 0.64} T ${w} ${h * 0.58} L ${w} ${h} L 0 ${h} Z" fill="${c4}" opacity="0.72"/>
      <path d="M0 ${h * 0.78} Q ${w * 0.35 + shiftX} ${h * 0.58} ${w * 0.72 + shiftX} ${h * 0.74} T ${w} ${h * 0.70} L ${w} ${h} L 0 ${h} Z" fill="#1E1B18" opacity="0.88"/>
      <line x1="${w * 0.12}" y1="${h * 0.88}" x2="${w * 0.46}" y2="${h * 0.88}" stroke="${c3}" stroke-width="3" opacity="0.5"/>
    `;
  } else if (motif === 'coast') {
    foreground = `
      <circle cx="${sunX}" cy="${h * 0.28}" r="${Math.round(w * 0.08)}" fill="#FFF6DE" opacity="0.94"/>
      <rect x="0" y="${h * 0.54}" width="${w}" height="${h * 0.46}" fill="${c3}" opacity="0.88"/>
      <path d="M0 ${h * 0.63} Q ${w * 0.25 + shiftX} ${h * 0.59} ${w * 0.5} ${h * 0.63} T ${w} ${h * 0.63}" stroke="#FFF" stroke-width="5" fill="none" opacity="0.5"/>
      <path d="M0 ${h * 0.72} Q ${w * 0.3 + shiftX} ${h * 0.68} ${w * 0.6} ${h * 0.72} T ${w} ${h * 0.72}" stroke="#FFF" stroke-width="4" fill="none" opacity="0.4"/>
      <path d="M0 ${h * 0.82} Q ${w * 0.4} ${h * 0.77} ${w} ${h * 0.84} L ${w} ${h} L 0 ${h} Z" fill="${c4}"/>
      <polygon points="${w * 0.24 + shiftX},${h * 0.54} ${w * 0.28 + shiftX},${h * 0.36} ${w * 0.34 + shiftX},${h * 0.54}" fill="#FFF9F0"/>
    `;
  } else if (motif === 'city' || motif === 'night') {
    const bars = [0.46, 0.34, 0.52, 0.28, 0.42, 0.36, 0.5, 0.32, 0.44, 0.38];
    const bw = Math.ceil(w / bars.length);
    const buildings = bars
      .map((ratio, idx) => {
        const bx = idx * bw + shiftX;
        const by = Math.round(h * ratio);
        const bh = h - by;
        let wins = '';
        for (let wy = by + 24; wy < h - 30; wy += 34) {
          for (let wx = bx + 16; wx < bx + bw - 20; wx += 26) {
            if ((wx + wy + idx) % 3 !== 0) {
              wins += `<rect x="${wx}" y="${wy}" width="11" height="16" rx="2" fill="${c3}" opacity="0.82"/>`;
            }
          }
        }
        return `<rect x="${bx}" y="${by}" width="${bw - 6}" height="${bh}" fill="${c4}"/>${wins}`;
      })
      .join('');
    foreground = `
      <circle cx="${w * 0.82}" cy="${h * 0.2}" r="${Math.round(w * 0.06)}" fill="#FFF3D1" opacity="0.9"/>
      ${buildings}
    `;
  } else if (motif === 'cafe') {
    foreground = `
      <rect x="0" y="${h * 0.58}" width="${w}" height="${h * 0.42}" fill="${c4}"/>
      <ellipse cx="${w * 0.5 + shiftX}" cy="${h * 0.72}" rx="${w * 0.24}" ry="${h * 0.06}" fill="#EAE0D5"/>
      <rect x="${w * 0.36 + shiftX}" y="${h * 0.44}" width="${w * 0.28}" height="${h * 0.28}" rx="28" fill="#FAF6EE" stroke="#2D2520" stroke-width="5"/>
      <ellipse cx="${w * 0.5 + shiftX}" cy="${h * 0.46}" rx="${w * 0.12}" ry="${h * 0.032}" fill="${c3}"/>
      <path d="M ${w * 0.64 + shiftX} ${h * 0.50} C ${w * 0.74 + shiftX} ${h * 0.50} ${w * 0.74 + shiftX} ${h * 0.65} ${w * 0.64 + shiftX} ${h * 0.65}" fill="none" stroke="#FAF6EE" stroke-width="14"/>
      <path d="M ${w * 0.46 + shiftX} ${h * 0.38} Q ${w * 0.43 + shiftX} ${h * 0.30} ${w * 0.48 + shiftX} ${h * 0.24}" fill="none" stroke="#FFFFFF" stroke-width="5" opacity="0.7" stroke-linecap="round"/>
      <path d="M ${w * 0.54 + shiftX} ${h * 0.37} Q ${w * 0.57 + shiftX} ${h * 0.29} ${w * 0.52 + shiftX} ${h * 0.22}" fill="none" stroke="#FFFFFF" stroke-width="5" opacity="0.7" stroke-linecap="round"/>
    `;
  } else {
    // autumn foliage
    let leaves = '';
    for (let i = 0; i < 24; i++) {
      const lx = ((i * 137) % (w - 80)) + 40 + shiftX;
      const ly = ((i * 97) % Math.round(h * 0.75)) + 40;
      const lr = 24 + (i % 4) * 14;
      const col = i % 3 === 0 ? c3 : i % 3 === 1 ? c4 : '#E8B86D';
      leaves += `<circle cx="${lx}" cy="${ly}" r="${lr}" fill="${col}" opacity="0.82"/>`;
    }
    foreground = `
      <rect x="${w * 0.47 + shiftX}" y="${h * 0.32}" width="${w * 0.06}" height="${h * 0.68}" fill="#3D2B1F"/>
      ${leaves}
    `;
  }

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
    <defs>
      <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${c1}"/>
        <stop offset="100%" stop-color="${c2}"/>
      </linearGradient>
    </defs>
    <rect width="${w}" height="${h}" fill="url(#bg)"/>
    ${foreground}
    <rect x="28" y="${h - 68}" width="${Math.min(w - 56, 360)}" height="42" rx="12" fill="rgba(20,18,16,0.45)"/>
    <text x="46" y="${h - 40}" font-family="sans-serif" font-size="22" font-weight="600" fill="#FAF6EE">${label}</text>
  </svg>`;
}

export async function generateDemoLibrary(): Promise<{
  dir: string;
  generatedCount: number;
}> {
  await fs.mkdir(DEMO_LIBRARY_DIR, { recursive: true });

  const now = new Date();
  const curYear = now.getFullYear();
  const curMonth = now.getMonth(); // 0-indexed
  const curDay = now.getDate();

  const specs: DemoSpec[] = [
    // Current year — current month (rich month with burst stacks + screenshots for immediate cleanup demo!)
    {
      filename: 'IMG_4001_sunset_burst_sharp.jpg',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 4)), 17, 42, 10),
      width: 1200,
      height: 900,
      palette: ['#E87A5D', '#F6C28B', '#FFF0C2', '#6D3B47'],
      motif: 'sunset',
      label: '橘子海日落 · 最佳帧',
      blur: 0,
      shiftX: 0,
    },
    {
      filename: 'IMG_4002_sunset_burst_blur1.jpg',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 4)), 17, 42, 12),
      width: 1200,
      height: 900,
      palette: ['#E87A5D', '#F6C28B', '#FFF0C2', '#6D3B47'],
      motif: 'sunset',
      label: '橘子海日落 · 轻微抖动',
      blur: 3.5,
      shiftX: 8,
    },
    {
      filename: 'IMG_4003_sunset_burst_blur2.jpg',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 4)), 17, 42, 15),
      width: 1200,
      height: 900,
      palette: ['#E87A5D', '#F6C28B', '#FFF0C2', '#6D3B47'],
      motif: 'sunset',
      label: '橘子海日落 · 虚焦连拍',
      blur: 6.5,
      shiftX: -10,
    },
    {
      filename: 'IMG_4010_cafe_morning_1.jpg',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 2)), 9, 18, 0),
      width: 960,
      height: 1200,
      palette: ['#D9C5B2', '#F3EAE0', '#5C3A21', '#8D6E63'],
      motif: 'cafe',
      label: '周末手冲咖啡 · 清晰',
      blur: 0,
      shiftX: 0,
    },
    {
      filename: 'IMG_4011_cafe_morning_2.jpg',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 2)), 9, 18, 4),
      width: 960,
      height: 1200,
      palette: ['#D9C5B2', '#F3EAE0', '#5C3A21', '#8D6E63'],
      motif: 'cafe',
      label: '周末手冲咖啡 · 连拍2',
      blur: 4.5,
      shiftX: 6,
    },
    {
      filename: 'Screenshot_2026_receipt.png',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 1)), 13, 15, 0),
      width: 820,
      height: 1400,
      palette: ['#C84B31', '#E8B86D', '#1F2937', '#F3F4F6'],
      motif: 'screenshot',
      label: '快递订单截图（可清理）',
      isPng: true,
    },
    {
      filename: 'Screenshot_2026_chat_note.png',
      date: new Date(curYear, curMonth, Math.max(1, Math.min(28, curDay - 1)), 19, 30, 0),
      width: 820,
      height: 1400,
      palette: ['#2D5A4C', '#9AD1BC', '#1F2937', '#F3F4F6'],
      motif: 'screenshot',
      label: '临时备忘录截图',
      isPng: true,
    },
    {
      filename: 'IMG_4020_city_twilight.jpg',
      date: new Date(curYear, curMonth, curDay, 20, 10, 0),
      width: 1280,
      height: 960,
      palette: ['#263159', '#5A4A78', '#F4C95D', '#181D31'],
      motif: 'city',
      label: '城市暮色天际线',
    },
    {
      filename: 'IMG_4025_autumn_park.jpg',
      date: new Date(curYear, curMonth, Math.min(28, curDay), 15, 22, 0),
      width: 1200,
      height: 900,
      palette: ['#F4E4C1', '#E2B47E', '#C84B31', '#8F3A26'],
      motif: 'autumn',
      label: '秋日梧桐午后',
    },

    // Current year — earlier months
    {
      filename: 'IMG_3801_coast_trip_1.jpg',
      date: new Date(curYear, 6, 12, 11, 5, 0),
      width: 1280,
      height: 900,
      palette: ['#6EC3E8', '#BCE7F5', '#2B7DA8', '#E5C69A'],
      motif: 'coast',
      label: '七月海边帆船 · 最佳',
    },
    {
      filename: 'IMG_3802_coast_trip_2.jpg',
      date: new Date(curYear, 6, 12, 11, 5, 3),
      width: 1280,
      height: 900,
      palette: ['#6EC3E8', '#BCE7F5', '#2B7DA8', '#E5C69A'],
      motif: 'coast',
      label: '七月海边帆船 · 模糊',
      blur: 5.5,
      shiftX: 9,
    },
    {
      filename: 'IMG_3803_coast_trip_3.jpg',
      date: new Date(curYear, 6, 12, 11, 5, 6),
      width: 1280,
      height: 900,
      palette: ['#6EC3E8', '#BCE7F5', '#2B7DA8', '#E5C69A'],
      motif: 'coast',
      label: '七月海边帆船 · 连拍3',
      blur: 3.2,
      shiftX: -7,
    },
    {
      filename: 'IMG_3810_mountain_hike.jpg',
      date: new Date(curYear, 6, 18, 7, 25, 0),
      width: 1200,
      height: 900,
      palette: ['#4D7C6F', '#B6D3C1', '#FFE099', '#25433B'],
      motif: 'mountain',
      label: '清晨山脊云海',
    },
    {
      filename: 'Screenshot_july_boarding.png',
      date: new Date(curYear, 6, 20, 14, 0, 0),
      width: 820,
      height: 1400,
      palette: ['#3B5998', '#90B4ED', '#1E293B', '#F8FAFC'],
      motif: 'screenshot',
      label: '登机牌截图（过期）',
      isPng: true,
    },
    {
      filename: 'IMG_3601_spring_cafe.jpg',
      date: new Date(curYear, 3, 6, 15, 40, 0),
      width: 960,
      height: 1200,
      palette: ['#E9D5C0', '#FAF3EB', '#6E473B', '#A37B67'],
      motif: 'cafe',
      label: '四月街角咖啡馆',
    },
    {
      filename: 'IMG_3608_spring_park.jpg',
      date: new Date(curYear, 3, 19, 16, 12, 0),
      width: 1200,
      height: 900,
      palette: ['#F9DFDC', '#F3B7B2', '#D96B6B', '#6A4C55'],
      motif: 'autumn',
      label: '樱花季公园漫步',
    },

    // Previous year (curYear - 1) — includes On This Day!
    {
      filename: 'IMG_2901_on_this_day_last_year.jpg',
      date: new Date(curYear - 1, curMonth, curDay, 18, 25, 0),
      width: 1280,
      height: 900,
      palette: ['#D86C4F', '#F3B479', '#FFF1C9', '#4A2C3B'],
      motif: 'sunset',
      label: `${curYear - 1} 年那年今日 · 晚霞`,
    },
    {
      filename: 'IMG_2811_autumn_forest_1.jpg',
      date: new Date(curYear - 1, 9, 14, 15, 10, 0),
      width: 1200,
      height: 900,
      palette: ['#E7C89E', '#D58F56', '#B33F2A', '#5E2B1F'],
      motif: 'autumn',
      label: '十月红叶小径 · 最佳',
    },
    {
      filename: 'IMG_2812_autumn_forest_2.jpg',
      date: new Date(curYear - 1, 9, 14, 15, 10, 4),
      width: 1200,
      height: 900,
      palette: ['#E7C89E', '#D58F56', '#B33F2A', '#5E2B1F'],
      motif: 'autumn',
      label: '十月红叶小径 · 虚焦',
      blur: 5.0,
      shiftX: 6,
    },
    {
      filename: 'IMG_2504_summer_sea.jpg',
      date: new Date(curYear - 1, 7, 9, 16, 45, 0),
      width: 1280,
      height: 900,
      palette: ['#53A8D6', '#A7DCF2', '#1C6491', '#E2C391'],
      motif: 'coast',
      label: '八月盛夏海浪',
    },
    {
      filename: 'IMG_2205_night_walk.jpg',
      date: new Date(curYear - 1, 4, 21, 21, 30, 0),
      width: 1280,
      height: 960,
      palette: ['#4D7C6F', '#B6D3C1', '#FFE099', '#25433B'],
      motif: 'mountain',
      label: '五月山谷晴日',
    },
    {
      filename: 'Screenshot_2025_wifi.png',
      date: new Date(curYear - 1, 4, 22, 10, 12, 0),
      width: 820,
      height: 1400,
      palette: ['#7A4988', '#C6A4D4', '#1F2937', '#F9FAFB'],
      motif: 'screenshot',
      label: '酒店 Wi-Fi 截图',
      isPng: true,
    },
    {
      filename: 'IMG_2012_winter_hill.jpg',
      date: new Date(curYear - 1, 1, 8, 9, 40, 0),
      width: 1200,
      height: 900,
      palette: ['#8DA4BE', '#D7E3EE', '#FFF5DC', '#35495E'],
      motif: 'mountain',
      label: '二月冬日雪山',
    },

    // Two years ago (curYear - 2) — also includes On This Day!
    {
      filename: 'IMG_1901_on_this_day_2y.jpg',
      date: new Date(curYear - 2, curMonth, curDay, 16, 5, 0),
      width: 1200,
      height: 900,
      palette: ['#2F5D62', '#8BBABB', '#FDE9B5', '#1F3A3D'],
      motif: 'mountain',
      label: `${curYear - 2} 年那年今日 · 远山`,
    },
    {
      filename: 'IMG_1704_harbor_night.jpg',
      date: new Date(curYear - 2, 10, 3, 20, 18, 0),
      width: 1280,
      height: 960,
      palette: ['#F4E4C1', '#E2B47E', '#C84B31', '#8F3A26'],
      motif: 'autumn',
      label: '十一月银杏大道',
    },
    {
      filename: 'IMG_1509_summer_island.jpg',
      date: new Date(curYear - 2, 5, 27, 13, 50, 0),
      width: 1280,
      height: 900,
      palette: ['#4EB8D4', '#BCEBF2', '#1C7894', '#EAD2A6'],
      motif: 'coast',
      label: '六月海岛假期',
    },
    {
      filename: 'IMG_1203_morning_brew.jpg',
      date: new Date(curYear - 2, 2, 15, 8, 55, 0),
      width: 960,
      height: 1200,
      palette: ['#CBB299', '#F2E7DC', '#4F301B', '#7D5A44'],
      motif: 'cafe',
      label: '三月晨间拿铁',
    },
  ];

  let generatedCount = 0;

  for (const spec of specs) {
    const outPath = path.join(DEMO_LIBRARY_DIR, spec.filename);
    const svg = buildSceneSvg(spec);
    let pipeline = sharp(Buffer.from(svg));
    if (spec.blur && spec.blur > 0) {
      pipeline = pipeline.blur(spec.blur);
    }

    if (spec.isPng) {
      await pipeline.png({ compressionLevel: 6 }).toFile(outPath);
    } else {
      await pipeline.jpeg({ quality: 92 }).toFile(outPath);
    }

    // Set file atime/mtime to the exact target photo date
    await fs.utimes(outPath, spec.date, spec.date);
    generatedCount++;
  }

  // Generate 2 sample demo videos so the Big Video diagnostics & cleanup flow works out of the box
  const demoVideos = [
    { filename: 'VID_2025_kyoto_night_4k.mp4', date: new Date(curYear, 10, 9, 20, 15, 0), sizeBytes: 18 * 1024 * 1024 },
    { filename: 'VID_2025_coast_sunset.mov', date: new Date(curYear, 10, 14, 17, 45, 0), sizeBytes: 11 * 1024 * 1024 },
  ];
  for (const v of demoVideos) {
    const vp = path.join(DEMO_LIBRARY_DIR, v.filename);
    const header = Buffer.from([
      0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70, // ftyp box
      0x6d, 0x70, 0x34, 0x32, 0x00, 0x00, 0x00, 0x00,
      0x6d, 0x70, 0x34, 0x32, 0x69, 0x73, 0x6f, 0x6d,
    ]);
    const fh = await fs.open(vp, 'w');
    try {
      await fh.write(header, 0, header.length, 0);
      await fh.truncate(v.sizeBytes);
    } finally {
      await fh.close();
    }
    await fs.utimes(vp, v.date, v.date);
    generatedCount++;
  }

  return { dir: DEMO_LIBRARY_DIR, generatedCount };
}
