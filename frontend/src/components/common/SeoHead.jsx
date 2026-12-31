import { useEffect } from 'react';

export default function SeoHead({
  title = 'Arun Wholesale Mandi – FreshBulk Wholesale Vegetable Marketplace',
  description = 'Fresh Vegetables. Better Prices. Wholesale B2B vegetable supply for hotels, supermarkets, caterers, and retailers.',
  noIndex = false,
}) {
  useEffect(() => {
    document.title = title;

    let descTag = document.querySelector('meta[name="description"]');
    if (!descTag) {
      descTag = document.createElement('meta');
      descTag.name = 'description';
      document.head.appendChild(descTag);
    }
    descTag.content = description;

    let robotsTag = document.querySelector('meta[name="robots"]');
    if (!robotsTag) {
      robotsTag = document.createElement('meta');
      robotsTag.name = 'robots';
      document.head.appendChild(robotsTag);
    }
    robotsTag.content = noIndex ? 'noindex, nofollow' : 'index, follow';
  }, [title, description, noIndex]);

  return null;
}
