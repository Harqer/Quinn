import { LitElement, html, css } from 'lit';
import { customElement, property, query } from 'lit/decorators.js';

@customElement('gesture-canvas')
export class GestureCanvas extends LitElement {
  static override styles = css`
    :host {
      display: block;
      position: absolute;
      inset: 0;
      pointer-events: auto;
    }
    canvas {
      width: 100%;
      height: 100%;
      touch-action: none;
    }
  `;

  @property({ type: Array }) points: { x: number; y: number }[] = [];

  @query('canvas') canvasElement!: HTMLCanvasElement;
  private ctx: CanvasRenderingContext2D | null = null;

  override firstUpdated() {
    if (this.canvasElement) {
      this.ctx = this.canvasElement.getContext('2d');
      this.resizeCanvas();
      window.addEventListener('resize', () => this.resizeCanvas());
    }
  }

  private resizeCanvas() {
    if (this.canvasElement) {
      this.canvasElement.width = this.clientWidth;
      this.canvasElement.height = this.clientHeight;
      this.draw();
    }
  }

  override updated(changedProperties: Map<string, any>) {
    if (changedProperties.has('points')) {
      this.draw();
    }
  }

  private draw() {
    if (!this.ctx || !this.canvasElement) return;
    this.ctx.clearRect(0, 0, this.canvasElement.width, this.canvasElement.height);
    if (this.points.length < 2) return;

    this.ctx.beginPath();
    this.ctx.strokeStyle = '#00ff88';
    this.ctx.lineWidth = 4;
    this.ctx.lineCap = 'round';
    const firstPoint = this.points[0];
    if (!firstPoint) return;
    this.ctx.moveTo(firstPoint.x, firstPoint.y);
    for (const point of this.points.slice(1)) {
      this.ctx.lineTo(point.x, point.y);
    }
    this.ctx.stroke();
  }

  override render() {
    return html`<canvas></canvas>`;
  }
}
