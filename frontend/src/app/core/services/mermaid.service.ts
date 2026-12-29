import { Injectable } from '@angular/core';

type MermaidApi = typeof import('mermaid').default;

@Injectable({ providedIn: 'root' })
export class MermaidService {
  private mermaidPromise: Promise<MermaidApi> | null = null;
  private sequence = 0;

  async render(code: string): Promise<string> {
    const mermaid = await this.load();
    const id = `springmaster-mermaid-${++this.sequence}`;
    try {
      const { svg } = await mermaid.render(id, code);
      return svg;
    } finally {
      // Mermaid can leave temporary nodes behind when rendering fails or races.
      document.getElementById(id)?.remove();
      document.getElementById(`d${id}`)?.remove();
    }
  }

  private load(): Promise<MermaidApi> {
    if (!this.mermaidPromise) {
      this.mermaidPromise = import('mermaid').then(({ default: mermaid }) => {
        mermaid.initialize({
          startOnLoad: false,
          securityLevel: 'strict',
          theme: 'base',
          fontFamily: 'Inter, ui-sans-serif, system-ui, sans-serif',
          themeVariables: {
            primaryColor: '#eef2ff',
            primaryTextColor: '#0f172a',
            primaryBorderColor: '#6366f1',
            lineColor: '#64748b',
            secondaryColor: '#f8fafc',
            tertiaryColor: '#f1f5f9',
            fontSize: '14px',
            clusterBkg: '#f8fafc',
            clusterBorder: '#cbd5e1',
            actorBkg: '#eef2ff',
            actorBorder: '#6366f1',
            actorTextColor: '#1e1b4b',
            signalColor: '#475569',
            signalTextColor: '#334155',
            labelBoxBkgColor: '#eef2ff',
            labelBoxBorderColor: '#6366f1',
            labelTextColor: '#1e1b4b',
            noteBkgColor: '#fef9c3',
            noteBorderColor: '#f59e0b',
            noteTextColor: '#713f12',
          },
          flowchart: { curve: 'basis', useMaxWidth: true },
          sequence: { useMaxWidth: true, wrap: true },
          er: { useMaxWidth: true },
        });
        return mermaid;
      });
    }
    return this.mermaidPromise;
  }
}
