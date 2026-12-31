/**
 * Formats an amount in Indian Rupees (INR) for wholesale display.
 *
 * @param {number} amount
 * @returns {string}
 */
export function formatInr(amount) {
  if (typeof amount !== 'number' || Number.isNaN(amount)) {
    return '₹0';
  }
  return `₹${amount.toLocaleString('en-IN')}`;
}

/**
 * Formats weight quantities in kilograms.
 *
 * @param {number} kg
 * @returns {string}
 */
export function formatKg(kg) {
  return `${kg} kg`;
}
