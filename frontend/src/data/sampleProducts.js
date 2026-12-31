/**
 * Generates an inline SVG data URI for clean, self-contained vegetable card artwork.
 * Avoids external image hotlink failures while still supporting <img> fallback handling.
 */
function createProduceArtwork(label, primaryColor, secondaryColor, accentColor) {
  const svg = `
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 220" fill="none">
      <rect width="320" height="220" fill="#F0FDF4"/>
      <circle cx="160" cy="102" r="64" fill="${secondaryColor}" opacity="0.24"/>
      <circle cx="145" cy="108" r="40" fill="${primaryColor}"/>
      <circle cx="182" cy="116" r="32" fill="${secondaryColor}"/>
      <path d="M150 66C162 52 178 52 186 60C174 72 162 74 150 66Z" fill="${accentColor}"/>
      <rect x="20" y="172" width="280" height="30" rx="8" fill="#FFFFFF" opacity="0.92"/>
      <text x="160" y="192" text-anchor="middle" fill="#166534" font-family="sans-serif" font-size="13" font-weight="700">${label} · Demo Visual</text>
    </svg>
  `.trim();
  return `data:image/svg+xml;utf8,${encodeURIComponent(svg)}`;
}

/**
 * Phase 1 local demonstration wholesale vegetable catalog.
 * Note: Prices and stock statuses below are sample placeholder values for UI demonstration only,
 * not live market prices or real-time inventory.
 */
export const SAMPLE_PRODUCTS = [
  {
    id: 'demo-tomato',
    name: 'Tomato',
    category: 'Fresh Vegetables',
    pricePerKg: 24,
    minOrderKg: 10,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Grade A',
    unitNote: 'Packed in 10 kg & 25 kg ventilated crates',
    image: createProduceArtwork('Fresh Tomato', '#DC2626', '#EF4444', '#15803D'),
  },
  {
    id: 'demo-onion',
    name: 'Onion',
    category: 'Root Vegetables',
    pricePerKg: 32,
    minOrderKg: 25,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Grade A',
    unitNote: 'Dry-cured red onions in 25 kg & 50 kg mesh sacks',
    image: createProduceArtwork('Red Onion', '#9333EA', '#A855F7', '#16A34A'),
  },
  {
    id: 'demo-potato',
    name: 'Potato',
    category: 'Root Vegetables',
    pricePerKg: 28,
    minOrderKg: 25,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Wholesale Select',
    unitNote: 'Washed medium-large tubers in 25 kg & 50 kg bags',
    image: createProduceArtwork('Table Potato', '#D97706', '#F59E0B', '#15803D'),
  },
  {
    id: 'demo-carrot',
    name: 'Carrot',
    category: 'Root Vegetables',
    pricePerKg: 40,
    minOrderKg: 10,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Grade A',
    unitNote: 'Sorted crisp carrots in 10 kg & 20 kg packs',
    image: createProduceArtwork('Orange Carrot', '#EA580C', '#FB923C', '#16A34A'),
  },
  {
    id: 'demo-cabbage',
    name: 'Cabbage',
    category: 'Leafy Vegetables',
    pricePerKg: 20,
    minOrderKg: 10,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Grade A',
    unitNote: 'Compact green heads for kitchens & retail',
    image: createProduceArtwork('Green Cabbage', '#15803D', '#22C55E', '#166534'),
  },
  {
    id: 'demo-cauliflower',
    name: 'Cauliflower',
    category: 'Seasonal Vegetables',
    pricePerKg: 35,
    minOrderKg: 10,
    stockStatus: 'Limited Lot (Demo)',
    inStock: true,
    grade: 'Grade A',
    unitNote: 'Trimmed curds in protective 10 kg crates',
    image: createProduceArtwork('Cauliflower', '#16A34A', '#DCFCE7', '#166534'),
  },
  {
    id: 'demo-green-chilli',
    name: 'Green Chilli',
    category: 'Fresh Vegetables',
    pricePerKg: 60,
    minOrderKg: 5,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Export Grade',
    unitNote: 'Stem-intact pungent chillies in 5 kg & 10 kg bags',
    image: createProduceArtwork('Green Chilli', '#166534', '#22C55E', '#15803D'),
  },
  {
    id: 'demo-brinjal',
    name: 'Brinjal',
    category: 'Fresh Vegetables',
    pricePerKg: 30,
    minOrderKg: 10,
    stockStatus: 'In Stock (Demo)',
    inStock: true,
    grade: 'Grade A',
    unitNote: 'Glossy uniform brinjals packed in 10 kg baskets',
    image: createProduceArtwork('Fresh Brinjal', '#6B21A8', '#9333EA', '#16A34A'),
  },
];

/**
 * Sample 7-day demonstration price trend data for Recharts preview on Market Prices page.
 * Not live market data.
 */
export const SAMPLE_MARKET_TRENDS = [
  { day: 'Day 1', tomato: 22, onion: 30, potato: 27 },
  { day: 'Day 2', tomato: 23, onion: 31, potato: 27 },
  { day: 'Day 3', tomato: 25, onion: 31, potato: 28 },
  { day: 'Day 4', tomato: 24, onion: 33, potato: 28 },
  { day: 'Day 5', tomato: 26, onion: 32, potato: 29 },
  { day: 'Day 6', tomato: 24, onion: 32, potato: 28 },
  { day: 'Day 7', tomato: 24, onion: 32, potato: 28 },
];
