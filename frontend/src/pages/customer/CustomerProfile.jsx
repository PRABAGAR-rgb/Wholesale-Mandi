import { Link } from 'react-router-dom';
import Profile from '../profile/Profile';
import { ROUTES } from '../../constants/routes';

export default function CustomerProfile() {
  return (
    <div className="space-y-4">
      <div className="mx-auto max-w-4xl px-4 pt-6 sm:px-6">
        <Link to={ROUTES.CUSTOMER_DASHBOARD} className="text-xs font-semibold text-primary hover:underline">
          &larr; Back to Customer Dashboard
        </Link>
      </div>
      <Profile />
    </div>
  );
}
