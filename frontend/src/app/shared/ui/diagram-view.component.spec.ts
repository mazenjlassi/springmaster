import { ComponentFixture, TestBed, fakeAsync, flushMicrotasks } from '@angular/core/testing';
import { MermaidService } from '../../core/services/mermaid.service';
import { DiagramViewComponent } from './diagram-view.component';

describe('DiagramViewComponent', () => {
  let fixture: ComponentFixture<DiagramViewComponent>;
  let mermaid: jasmine.SpyObj<MermaidService>;

  beforeEach(async () => {
    mermaid = jasmine.createSpyObj<MermaidService>('MermaidService', ['render']);
    await TestBed.configureTestingModule({
      imports: [DiagramViewComponent],
      providers: [{ provide: MermaidService, useValue: mermaid }],
    }).compileComponents();
    fixture = TestBed.createComponent(DiagramViewComponent);
  });

  it('renders the SVG produced by the Mermaid service', fakeAsync(() => {
    mermaid.render.and.returnValue(Promise.resolve('<svg id="rendered"><g></g></svg>'));
    fixture.componentRef.setInput('code', 'flowchart LR\n  A --> B');
    fixture.detectChanges();

    let element: HTMLElement = fixture.nativeElement;
    expect(element.querySelector('[role="status"]')?.textContent).toContain('Rendering diagram');
    flushMicrotasks();
    fixture.detectChanges();

    element = fixture.nativeElement;
    expect(mermaid.render).toHaveBeenCalledWith('flowchart LR\n  A --> B');
    expect(element.querySelector('[id="rendered"]')).not.toBeNull();
    expect(element.querySelector('[role="status"]')).toBeNull();
  }));

  it('shows the raw Mermaid source when rendering fails', fakeAsync(() => {
    mermaid.render.and.returnValue(Promise.reject(new Error('parse error')));
    fixture.componentRef.setInput('code', 'flowchart LR\n  A -->');
    fixture.detectChanges();
    flushMicrotasks();
    fixture.detectChanges();

    const element: HTMLElement = fixture.nativeElement;
    expect(element.textContent).toContain('This diagram could not be rendered.');
    expect(element.querySelector('pre')?.textContent).toContain('flowchart LR');
    expect(element.querySelector('[role="status"]')).toBeNull();
  }));
});
