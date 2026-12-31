import { useEffect, useState } from 'react';
import Navbar from './Navbar';
import Footer from './Footer';
import MobileNavigation from './MobileNavigation';
import BackendStatusBadge from '../common/BackendStatusBadge';

/**
 * Primary accessible page shell containing skip-to-content navigation, offline notice,
 * sticky navbar, main landmark, footer, mobile bottom navigation, and backend badge.
 */
export default function MainLayout({ children }) {
  const [isOnline, setIsOnline] = useState(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    const goOnline = () => setIsOnline(true);
    const goOffline = () => setIsOnline(false);
    window.addEventListener('online', goOnline);
    window.addEventListener('offline', goOffline);
    return () => {
      window.removeEventListener('online', goOnline);
      window.removeEventListener('offline', goOffline);
    };
  }, []);

  return (
    <div className="flex min-h-screen flex-col bg-surface text-dark">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-primary focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-white"
      >
        Skip to main content
      </a>
      {!isOnline && (
        <div role="status" className="bg-amber-600 px-4 py-2 text-center text-xs font-semibold text-white">
          You are offline. Live mandi prices, stock availability, and checkout require an active internet connection.
        </div>
      )}
      <Navbar />
      <main id="main-content" tabIndex={-1} className="flex-1 focus:outline-none">
        {children}
      </main>
      <Footer />
      <MobileNavigation />
      <BackendStatusBadge />
    </div>
  );
}
