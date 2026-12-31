import { ROUTES } from './routes';

export { ROUTES };

export const BRAND = {
  name: 'FreshBulk',
  fullTitle: 'FreshBulk – Wholesale Vegetable Marketplace',
  tagline: 'Fresh Vegetables. Better Prices.',
  secondaryTagline: 'Your trusted wholesale vegetable marketplace.',
};

export const NAV_LINKS = [
  { label: 'Home', to: ROUTES.HOME },
  { label: 'Shop Vegetables', to: ROUTES.PRODUCTS },
  { label: 'Categories', to: ROUTES.CATEGORIES },
  { label: 'Market Prices', to: ROUTES.MARKET_PRICES },
  { label: 'About Us', to: ROUTES.ABOUT },
  { label: 'Contact Us', to: ROUTES.CONTACT },
];

export const VEGETABLE_CATEGORIES = [
  {
    id: 'fresh-vegetables',
    name: 'Fresh Vegetables',
    description: 'Daily staples including tomatoes, cabbage, cauliflower, brinjal, and green chillies.',
    accent: 'bg-green-50 text-green-800 border-green-200',
  },
  {
    id: 'leafy-vegetables',
    name: 'Leafy Vegetables',
    description: 'Spinach, coriander, and mint packed in wholesale bunches for commercial kitchens.',
    accent: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  },
  {
    id: 'root-vegetables',
    name: 'Root Vegetables',
    description: 'Onions, potatoes, carrots, radish, and beetroot sorted for bulk procurement.',
    accent: 'bg-amber-50 text-amber-800 border-amber-200',
  },
  {
    id: 'exotic-vegetables',
    name: 'Exotic Vegetables',
    description: 'Specialty produce including thick-wall capsicum and salad cucumbers.',
    accent: 'bg-teal-50 text-teal-800 border-teal-200',
  },
  {
    id: 'organic-vegetables',
    name: 'Organic Vegetables',
    description: 'Carefully sourced organic produce suited for specialty grocers and restaurants.',
    accent: 'bg-lime-50 text-lime-800 border-lime-200',
  },
  {
    id: 'seasonal-vegetables',
    name: 'Seasonal Vegetables',
    description: 'Peak-harvest regional vegetables available in bulk lots during harvest windows.',
    accent: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  },
];

export const WHY_CHOOSE_FEATURES = [
  {
    title: 'Bulk purchasing convenience',
    description: 'Order by kilogram, bunch, bag, or crate with minimum order and increment rules shown upfront.',
    icon: 'PackageCheck',
  },
  {
    title: 'Transparent pricing',
    description: 'View FreshBulk catalogue prices alongside configured bulk slab tiers before adding to your preview.',
    icon: 'BadgeIndianRupee',
  },
  {
    title: 'Multiple vegetable categories',
    description: 'Browse leafy greens, root crops, daily staples, organic lots, exotic varieties, and seasonal produce.',
    icon: 'Sprout',
  },
  {
    title: 'Quality information',
    description: 'Standardized Grade A, B, and C labels, origin location, and unit details on every product listing.',
    icon: 'ShieldCheck',
  },
  {
    title: 'Business-friendly shopping',
    description: 'Designed for hotels, restaurants, retailers, supermarkets, vegetable vendors, and caterers.',
    icon: 'Truck',
  },
  {
    title: 'Customer support',
    description: 'Clear wholesale guidance and account support across buyer, supplier, and partner onboarding.',
    icon: 'Headphones',
  },
];

export const HOW_IT_WORKS_STEPS = [
  {
    step: '01',
    title: 'Browse vegetables',
    description: 'Explore active wholesale categories, quality grades, and supplier listings.',
  },
  {
    step: '02',
    title: 'Select wholesale quantity',
    description: 'Pick bulk quantities aligned with minimum order rules and slab pricing tiers.',
  },
  {
    step: '03',
    title: 'Review your purchase',
    description: 'Use the cart preview and wishlist to organize procurement and estimated subtotals.',
  },
  {
    step: '04',
    title: 'Place an order when checkout becomes available',
    description: 'Complete orders and delivery scheduling in upcoming Phase 6 & 7 releases.',
  },
];

export const BUSINESS_CUSTOMERS = [
  {
    title: 'Hotels',
    description: 'Consistent kitchen supply across daily staples, leafy herbs, and specialty items.',
  },
  {
    title: 'Restaurants',
    description: 'Flexible minimum quantities with bulk slab visibility for weekly menu planning.',
  },
  {
    title: 'Retailers',
    description: 'Graded produce lots suitable for neighbourhood grocery shelves and fresh counters.',
  },
  {
    title: 'Supermarkets',
    description: 'Multi-category sourcing across conventional, exotic, and organic classifications.',
  },
  {
    title: 'Vegetable Vendors',
    description: 'Transparent unit rates per kg, bag, crate, or bunch to compare wholesale lots.',
  },
  {
    title: 'Catering Businesses',
    description: 'High-volume event quantities backed by real-time catalogue availability indicators.',
  },
];
