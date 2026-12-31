# FreshBulk UI/UX Design System (Phase 4)

## Colour Tokens (`frontend/src/index.css`)

| Token | Hex | Usage |
|---|---|---|
| `--color-primary` | `#166534` | Primary CTA buttons, announcement bar, active states, headings |
| `--color-primary-dark` | `#14532d` | Button hover states, dark footer background |
| `--color-secondary` | `#22c55e` | Leaf/brand accents |
| `--color-mint-bg` | `#f0fdf4` | Soft agricultural card fills, badge backgrounds, hero gradient |
| `--color-surface` | `#f8faf9` | Main application canvas background |
| `--color-dark` | `#1f2937` | Primary body copy and headings |
| `--color-muted` | `#6b7280` | Secondary metadata, labels, placeholders |
| `--color-border` | `#e5e7eb` | Card borders, dividers, table rules |
| `--color-accent` | `#f59e0b` | Wholesale bulk tier highlights, cart count badge |
| `--color-danger` | `#dc2626` | Stock-out alerts, wishlist heart state, error banners |

## Typography

- **Display headings (`h1`–`h4`):** `Poppins`, fallback sans-serif stack
- **Body & tabular data:** `Inter`, fallback sans-serif stack

## Reusable Patterns

- `LoadingSkeleton`: Card grid, table, and product-detail skeletons (`aria-busy="true"`).
- `ErrorState` & `EmptyState`: Consistent actionable recovery cards with retry/navigation triggers.
- `ProductCard` / `ProductList`: Lazy-loaded images with local SVG fallback (`fallback-vegetable.svg`), quality grade, organic badge, MOQ display, and disabled purchase action when out of stock.
- `MobileNavigation`: Sticky mobile bottom bar (`Home`, `Shop`, `Search`, `Cart`, `Account`) paired with header search toggle and responsive hamburger menu.
- `prefers-reduced-motion`: Respected globally in `frontend/src/index.css`.
