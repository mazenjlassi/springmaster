import { TestBed } from '@angular/core/testing';
import { HomeComponent } from './home.component';

describe('HomeComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [HomeComponent],
    }).compileComponents();
  });

  it('presents the revision platform value proposition and six modules', () => {
    const fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.querySelector('h1')?.textContent).toContain('not long tutorials');
    expect(element.querySelectorAll('article').length).toBe(6);
    expect(element.querySelectorAll('article h3').length).toBe(6);
    expect(element.textContent).toContain('Interactive quiz engine');
    expect(element.textContent).toContain('Interview practice');
  });
});
