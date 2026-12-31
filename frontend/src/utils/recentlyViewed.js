const STORAGE_KEY = 'freshbulk_recently_viewed_slugs';
const MAX_ITEMS = 10;

export function getRecentlyViewedSlugs() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed)
      ? parsed.filter((slug) => typeof slug === 'string' && slug.trim().length > 0).slice(0, MAX_ITEMS)
      : [];
  } catch {
    return [];
  }
}

export function recordRecentlyViewedSlug(slug) {
  if (!slug || typeof slug !== 'string') return [];
  const trimmed = slug.trim();
  const existing = getRecentlyViewedSlugs().filter((item) => item !== trimmed);
  const updated = [trimmed, ...existing].slice(0, MAX_ITEMS);
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(updated));
  } catch {
    // Ignore storage quota errors cleanly
  }
  return updated;
}
