import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ShellComponent } from './shell.component';

describe('ShellComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  it('renders the brand and all planned navigation entries', () => {
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;

    expect(element.textContent).toContain('SpringMaster');
    expect(element.querySelectorAll('aside nav li').length).toBe(8);
    expect(element.querySelectorAll('aside nav a').length).toBe(3);
    expect(element.querySelectorAll('aside nav [aria-disabled="true"]').length).toBe(5);
    const links = Array.from(element.querySelectorAll('aside nav a')).map((link) =>
      link.getAttribute('href'),
    );
    expect(links).toEqual(['/', '/topics', '/diagrams']);
  });

  it('opens and closes the mobile sidebar', () => {
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;
    const component = fixture.componentInstance;
    const aside = () => element.querySelector('aside') as HTMLElement;

    expect(component.sidebarOpen()).toBeFalse();
    expect(aside().classList).toContain('-translate-x-full');

    (element.querySelector('button[aria-label="Open navigation"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(component.sidebarOpen()).toBeTrue();
    expect(aside().classList).toContain('translate-x-0');

    (element.querySelector('button[aria-label="Close navigation"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(component.sidebarOpen()).toBeFalse();
  });
});
