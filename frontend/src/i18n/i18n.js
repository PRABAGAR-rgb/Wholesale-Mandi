import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import enTranslation from '../locales/en/translation.json';
import taTranslation from '../locales/ta/translation.json';
import hiTranslation from '../locales/hi/translation.json';

const LANG_STORAGE_KEY = 'freshbulk_lang';

function resolveInitialLang() {
  try {
    const saved = window?.localStorage?.getItem(LANG_STORAGE_KEY);
    if (saved && ['en', 'ta', 'hi'].includes(saved)) {
      return saved;
    }
  } catch {
    // Ignore environments without window.localStorage
  }
  return 'en';
}

i18n.use(initReactI18next).init({
  resources: {
    en: { translation: enTranslation },
    ta: { translation: taTranslation },
    hi: { translation: hiTranslation },
  },
  lng: resolveInitialLang(),
  fallbackLng: 'en',
  interpolation: {
    escapeValue: false,
  },
});

export function changeAppLanguage(lang) {
  i18n.changeLanguage(lang);
  try {
    window?.localStorage?.setItem(LANG_STORAGE_KEY, lang);
  } catch {
    // Ignore storage quota or SSR errors
  }
}

export default i18n;
