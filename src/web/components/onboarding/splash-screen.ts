/**
 * @AtomicLevel: Molecule
 * @SemanticPurpose: UI Component for splash-screen.ts
 */

import { LitElement, html } from 'lit';
import { customElement, property } from 'lit/decorators.js';
import { splashScreenStyles } from './splash-screen.styles';
import { t } from '../../utils/i18n-lit';

@customElement('splash-screen')
export class SplashScreen extends LitElement {
  static styles = splashScreenStyles;

  @property({ type: Object }) currentUser: any = null;

  render() {
    
  
    return html`
      <div id="splash">
        <span class="material-icons-round splash-icon">video_camera_front</span>
        <h1 class="splash-title">${t('Mave Camera Director')}</h1>
        <p class="splash-desc">
          ${t('Turn your camera feed into live generative music. Experience beautiful soundscapes evolving synchronously with your visual surroundings.')}
        </p>

        <!-- Cross-platform Mode Assurance Pill -->
        <div class="platform-badge mb-6">
          <span class="material-icons-round font-icon-green text-emerald-400">check_circle</span>
          <span>${t('Web & Mobile Cameras Supported — Glasses Companion Optional')}</span>
        </div>

        <!-- Authentic Firebase Authentication Area -->
        <div class="auth-section">
          <div class="auth-title">${t('Secure Developer Auth')}</div>
          ${this.currentUser ? html`
            <div class="auth-user-info">
              ${this.currentUser.photoURL ? html`
                <img src="${this.currentUser.photoURL}" class="auth-avatar" alt="Avatar" />
              ` : html`
                <span class="material-icons-round auth-fallback-avatar">account_circle</span>
              `}
              <div class="auth-details">
                <div class="auth-name">${this.currentUser.displayName || t("Authorized Developer")}</div>
                <div class="auth-email">${this.currentUser.email || t("Firebase Session Active")}</div>
              </div>
            </div>
            <button class="auth-btn-signout" @click=${(_event: MouseEvent) => this.dispatchEvent(new CustomEvent("logout", {bubbles: true, composed: true}))}>
              ${t('Sign Out')}
            </button>
          ` : html`
            <div class="auth-email" style="margin-bottom: 0.25rem;">${t('Enterprise Role Authentication Required')}</div>
            <button class="auth-btn-google" @click=${(_event: MouseEvent) => this.dispatchEvent(new CustomEvent("login-google", {bubbles: true, composed: true}))}>
              <span class="material-icons-round">login</span>
              ${t('Sign In with Google')}
            </button>
          `}
        </div>

        <button class="splash-btn" @click=${(_event: MouseEvent) => this.dispatchEvent(new CustomEvent("launch-experience", {bubbles: true, composed: true}))}>
          ${t('Launch Experience')}
        </button>
      </div>
    `;
  
  }
}
