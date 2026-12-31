const TAB_ID_KEY = 'freshbulk_tab_id';
const TAB_SESSION_ID_KEY = 'freshbulk_tab_session_id';
const COORD_CHANNEL_NAME = 'freshbulk_tab_coordination';

let inMemoryTabId = null;
let inMemorySessionId = null;
let instanceNonce = null;
let coordChannel = null;
let inflightInitPromise = null;

export function generateSecureUuid() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  if (typeof crypto !== 'undefined' && typeof crypto.getRandomValues === 'function') {
    const bytes = new Uint8Array(16);
    crypto.getRandomValues(bytes);
    bytes[6] = (bytes[6] & 0x0f) | 0x40;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
    return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
  }
  return `tab-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

function safeSessionStorage() {
  try {
    return typeof window !== 'undefined' && window.sessionStorage ? window.sessionStorage : null;
  } catch {
    return null;
  }
}

function getInstanceNonce() {
  if (!instanceNonce) {
    instanceNonce = generateSecureUuid();
  }
  return instanceNonce;
}

function ensureChannel() {
  if (coordChannel || typeof BroadcastChannel === 'undefined') {
    return coordChannel;
  }
  try {
    coordChannel = new BroadcastChannel(COORD_CHANNEL_NAME);
    coordChannel.onmessage = (event) => {
      const msg = event?.data;
      if (!msg || msg.senderNonce === getInstanceNonce()) return;
      if (msg.type === 'PING_TAB' && msg.tabId && msg.tabId === inMemoryTabId) {
        coordChannel.postMessage({
          type: 'PONG_TAB_ACTIVE',
          tabId: inMemoryTabId,
          ownerNonce: getInstanceNonce(),
          targetNonce: msg.senderNonce,
        });
      }
    };
  } catch {
    coordChannel = null;
  }
  return coordChannel;
}

function detectDuplicatedTabId(candidateTabId) {
  if (!candidateTabId || typeof BroadcastChannel === 'undefined') {
    return Promise.resolve(false);
  }
  const ch = ensureChannel();
  if (!ch) {
    return Promise.resolve(false);
  }

  return new Promise((resolve) => {
    const nonce = getInstanceNonce();
    let resolved = false;
    let timer = null;
    const finish = (duplicated) => {
      if (resolved) return;
      resolved = true;
      ch.removeEventListener('message', onReply);
      if (timer !== null) {
        clearTimeout(timer);
      }
      resolve(duplicated);
    };

    const onReply = (event) => {
      const msg = event?.data;
      if (
        msg?.type === 'PONG_TAB_ACTIVE' &&
        msg.tabId === candidateTabId &&
        msg.targetNonce === nonce
      ) {
        finish(true);
      }
    };

    ch.addEventListener('message', onReply);
    timer = setTimeout(() => finish(false), 60);
    ch.postMessage({ type: 'PING_TAB', tabId: candidateTabId, senderNonce: nonce });
  });
}

/**
 * Initializes this browser tab's unique identifier and detects cloned sessionStorage
 * resulting from browser "Duplicate Tab" or window.open.
 */
export async function initializeTabSession() {
  if (inflightInitPromise) {
    return inflightInitPromise;
  }

  inflightInitPromise = (async () => {
    const ss = safeSessionStorage();
    const storedTabId = ss?.getItem(TAB_ID_KEY) || null;
    const storedSessionId = ss?.getItem(TAB_SESSION_ID_KEY) || null;

    if (storedTabId && storedSessionId) {
      const isDuplicate = await detectDuplicatedTabId(storedTabId);
      if (isDuplicate) {
        const freshTabId = generateSecureUuid();
        inMemoryTabId = freshTabId;
        inMemorySessionId = null;
        ss?.setItem(TAB_ID_KEY, freshTabId);
        ss?.removeItem(TAB_SESSION_ID_KEY);
        ensureChannel();
        return { tabId: freshTabId, sessionId: null, wasDuplicated: true };
      }
      inMemoryTabId = storedTabId;
      inMemorySessionId = storedSessionId;
      ensureChannel();
      return { tabId: storedTabId, sessionId: storedSessionId, wasDuplicated: false };
    }

    const tabId = storedTabId || generateSecureUuid();
    inMemoryTabId = tabId;
    inMemorySessionId = storedSessionId;
    ss?.setItem(TAB_ID_KEY, tabId);
    ensureChannel();
    return { tabId, sessionId: storedSessionId, wasDuplicated: false };
  })().finally(() => {
    inflightInitPromise = null;
  });

  return inflightInitPromise;
}

export function getTabId() {
  if (!inMemoryTabId) {
    const ss = safeSessionStorage();
    inMemoryTabId = ss?.getItem(TAB_ID_KEY) || generateSecureUuid();
    ss?.setItem(TAB_ID_KEY, inMemoryTabId);
    ensureChannel();
  }
  return inMemoryTabId;
}

export function getTabSessionId() {
  if (inMemorySessionId) {
    return inMemorySessionId;
  }
  const ss = safeSessionStorage();
  const stored = ss?.getItem(TAB_SESSION_ID_KEY) || null;
  inMemorySessionId = stored;
  return stored;
}

export function setTabSessionId(sessionId) {
  const ss = safeSessionStorage();
  if (sessionId) {
    inMemorySessionId = String(sessionId);
    ss?.setItem(TAB_SESSION_ID_KEY, inMemorySessionId);
  } else {
    inMemorySessionId = null;
    ss?.removeItem(TAB_SESSION_ID_KEY);
  }
}

export function clearTabSessionId() {
  setTabSessionId(null);
}

export function closeTabCoordination() {
  if (coordChannel) {
    try {
      coordChannel.close();
    } catch {
      // ignore
    }
    coordChannel = null;
  }
}
