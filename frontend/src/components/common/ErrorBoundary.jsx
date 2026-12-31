import { Component } from 'react';

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="flex min-h-screen items-center justify-center bg-emerald-50 p-6">
          <div className="max-w-md rounded-2xl border border-emerald-200 bg-white p-8 text-center shadow-sm">
            <h1 className="font-display text-xl font-bold text-emerald-900">Something went wrong</h1>
            <p className="mt-2 text-sm text-gray-600">
              An unexpected UI rendering error occurred. Your session and orders remain safe.
            </p>
            <button
              type="button"
              onClick={() => window.location.assign('/')}
              className="mt-5 rounded-xl bg-emerald-800 px-5 py-2.5 text-sm font-semibold text-white hover:bg-emerald-900"
            >
              Return Home
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
