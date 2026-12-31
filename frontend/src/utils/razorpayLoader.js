let razorpayPromise = null;

export function loadRazorpayCheckoutScript() {
  if (typeof window !== 'undefined' && window.Razorpay) {
    return Promise.resolve(window.Razorpay);
  }
  if (!razorpayPromise) {
    razorpayPromise = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://checkout.razorpay.com/v1/checkout.js';
      script.async = true;
      script.onload = () => {
        if (window.Razorpay) resolve(window.Razorpay);
        else reject(new Error('Razorpay Checkout SDK failed to initialize.'));
      };
      script.onerror = () => reject(new Error('Unable to load Razorpay Checkout script. Check internet connectivity.'));
      document.body.appendChild(script);
    });
  }
  return razorpayPromise;
}
