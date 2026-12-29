import { NgClass } from '@angular/common';
import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { IconComponent, IconName } from '../ui/icon.component';

interface NavItem {
  label: string;
  route: string;
  icon: IconName;
  available: boolean;
}

interface NavSection {
  label: string;
  items: NavItem[];
}

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [NgClass, RouterOutlet, RouterLink, RouterLinkActive, IconComponent],
  templateUrl: './shell.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ShellComponent {
  readonly sidebarOpen = signal(false);

  readonly navSections: NavSection[] = [
    {
      label: 'Revision',
      items: [
        { label: 'Dashboard', route: '/', icon: 'home', available: true },
        { label: 'Topics', route: '/topics', icon: 'book', available: false },
        { label: 'Diagrams', route: '/diagrams', icon: 'diagram', available: false },
        { label: 'Quiz', route: '/quiz', icon: 'quiz', available: false },
      ],
    },
    {
      label: 'Practice',
      items: [
        { label: 'Code challenges', route: '/challenges', icon: 'code', available: false },
        { label: 'Interview practice', route: '/interview', icon: 'mic', available: false },
        { label: 'Progress', route: '/progress', icon: 'chart', available: false },
      ],
    },
    {
      label: 'Manage',
      items: [{ label: 'Admin', route: '/admin', icon: 'settings', available: false }],
    },
  ];

  toggleSidebar(): void {
    this.sidebarOpen.update((open) => !open);
  }

  closeSidebar(): void {
    this.sidebarOpen.set(false);
  }
}
