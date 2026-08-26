export const translations: Record<string, Record<string, string>> = {
  en: {
    "Mave Camera Director": "Mave Camera Director",
    "Millions of Songs.": "Millions of Songs.",
    "Free on Mave.": "Free on Mave.",
    "Sign up free": "Sign up free",
    "Continue with Google": "Continue with Google",
    "Continue with Facebook": "Continue with Facebook",
    "Continue with Apple": "Continue with Apple",
    "Log in": "Log in",
    "Turn your camera feed into live generative music. Experience beautiful soundscapes evolving synchronously with your visual surroundings.": "Turn your camera feed into live generative music. Experience beautiful soundscapes evolving synchronously with your visual surroundings.",
    "Web & Mobile Cameras Supported — Glasses Companion Optional": "Web & Mobile Cameras Supported — Glasses Companion Optional",
    "Secure Developer Auth": "Secure Developer Auth",
    "Authorized Developer": "Authorized Developer",
    "Firebase Session Active": "Firebase Session Active",
    "Sign Out": "Sign Out",
    "Enterprise Role Authentication Required": "Enterprise Role Authentication Required",
    "Sign In with Google": "Sign In with Google",
    "Launch Experience": "Launch Experience"
  },
  es: {
    "Mave Camera Director": "Mave Camera Director",
    "Millions of Songs.": "Millones de Canciones.",
    "Free on Mave.": "Gratis en Mave.",
    "Sign up free": "Regístrate gratis",
    "Continue with Google": "Continuar con Google",
    "Continue with Facebook": "Continuar con Facebook",
    "Continue with Apple": "Continuar con Apple",
    "Log in": "Iniciar sesión",
    "Turn your camera feed into live generative music. Experience beautiful soundscapes evolving synchronously with your visual surroundings.": "Convierte tu cámara en música generativa en vivo. Experimenta hermosos paisajes sonoros que evolucionan sincrónicamente con tu entorno visual.",
    "Web & Mobile Cameras Supported — Glasses Companion Optional": "Cámaras Web y Móviles Soportadas — Gafas Opcionales",
    "Secure Developer Auth": "Autenticación Segura de Desarrollador",
    "Authorized Developer": "Desarrollador Autorizado",
    "Firebase Session Active": "Sesión de Firebase Activa",
    "Sign Out": "Cerrar sesión",
    "Enterprise Role Authentication Required": "Se requiere autenticación de rol empresarial",
    "Sign In with Google": "Iniciar sesión con Google",
    "Launch Experience": "Iniciar Experiencia"
  },
  fr: {
    "Mave Camera Director": "Mave Camera Director",
    "Millions of Songs.": "Des millions de chansons.",
    "Free on Mave.": "Gratuit sur Mave.",
    "Sign up free": "Inscrivez-vous gratuitement",
    "Continue with Google": "Continuer avec Google",
    "Continue with Facebook": "Continuer avec Facebook",
    "Continue with Apple": "Continuer avec Apple",
    "Log in": "Se connecter",
    "Turn your camera feed into live generative music. Experience beautiful soundscapes evolving synchronously with your visual surroundings.": "Transformez votre flux de caméra en musique générative en direct. Découvrez de magnifiques paysages sonores évoluant de manière synchrone avec votre environnement visuel.",
    "Web & Mobile Cameras Supported — Glasses Companion Optional": "Caméras Web et Mobiles Prises en Charge — Lunettes en Option",
    "Secure Developer Auth": "Authentification Sécurisée",
    "Authorized Developer": "Développeur Autorisé",
    "Firebase Session Active": "Session Firebase Active",
    "Sign Out": "Se déconnecter",
    "Enterprise Role Authentication Required": "Authentification de rôle d'entreprise requise",
    "Sign In with Google": "Se connecter avec Google",
    "Launch Experience": "Lancer l'expérience"
  }
};

let currentLanguage = 'en';

export function setLanguage(lang: string) {
  currentLanguage = lang;
}

export function t(text: string): string {
  return translations[currentLanguage]?.[text] || translations['en']?.[text] || text;
}
