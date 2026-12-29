import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { MermaidService } from '../../core/services/mermaid.service';

@Component({
  selector: 'app-diagram-view',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="diagram-canvas relative flex min-h-[220px] items-center justify-center overflow-x-auto p-4">
      @if (loading()) {
        <div class="flex flex-col items-center gap-3 py-10 text-slate-500" role="status">
          <span
            class="h-6 w-6 animate-spin rounded-full border-2 border-indigo-200 border-t-indigo-600"
            aria-hidden="true"
          ></span>
          <span class="text-xs font-medium">Rendering diagram…</span>
        </div>
      }

      @if (failed()) {
        <div class="w-full rounded-lg bg-amber-50 p-4 text-sm text-amber-900 ring-1 ring-inset ring-amber-200">
          <p class="font-semibold">This diagram could not be rendered.</p>
          <p class="mt-1 text-xs text-amber-800">Raw Mermaid source is shown below.</p>
          <pre class="mt-3 overflow-x-auto rounded-lg bg-slate-950 p-3 font-mono text-xs leading-relaxed text-slate-100">{{ code() }}</pre>
        </div>
      }

      @if (svg(); as content) {
        <div
          class="mermaid-host w-full [&_svg]:mx-auto [&_svg]:h-auto [&_svg]:max-w-full"
          [innerHTML]="content"
        ></div>
      }
    </div>
  `,
})
export class DiagramViewComponent {
  private readonly mermaid = inject(MermaidService);
  private readonly sanitizer = inject(DomSanitizer);

  readonly code = input.required<string>();

  protected readonly svg = signal<SafeHtml | null>(null);
  protected readonly loading = signal(true);
  protected readonly failed = signal(false);

  constructor() {
    effect((onCleanup) => {
      const source = this.code();
      let cancelled = false;
      onCleanup(() => {
        cancelled = true;
      });

      this.loading.set(true);
      this.failed.set(false);
      this.svg.set(null);

      this.mermaid
        .render(source)
        .then((rendered) => {
          if (cancelled) {
            return;
          }
          this.svg.set(this.sanitizer.bypassSecurityTrustHtml(rendered));
          this.loading.set(false);
        })
        .catch(() => {
          if (cancelled) {
            return;
          }
          this.failed.set(true);
          this.loading.set(false);
        });
    });
  }
}
