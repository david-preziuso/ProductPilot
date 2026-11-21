import { Component } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="shell">
      <a class="skip" href="#content">Skip to content</a>
      <aside class="sidebar">
        <div class="brand">
          <div class="mark" aria-hidden="true">P</div>
          <div>
            <strong>ProductPilot</strong>
            <span [attr.title]="workspaceName">{{ workspaceName }}</span>
          </div>
        </div>
        <nav class="nav" aria-label="Primary">
          @for (group of navGroups; track group.id) {
            <div class="nav-group" role="group" [attr.aria-labelledby]="group.id">
              <p class="nav-label" [id]="group.id">{{ group.label }}</p>
              @for (item of group.items; track item.path) {
                <a [routerLink]="item.path" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: item.exact }">{{ item.label }}</a>
              }
            </div>
          }
        </nav>
        <footer>
          <div>{{ auth.session()?.user?.fullName }}</div>
          <button type="button" (click)="logout()">Sign out</button>
        </footer>
      </aside>
      <main id="content" class="main" tabindex="-1">
        @if (workspace) {
          <div class="banner">
            @if (workspace.demo) { Northstar is a synthetic demo workspace. }
            AI {{ system?.aiMode === 'LIVE' ? 'uses the configured model' : 'classification and similarity are simulated' }}.
            GitHub issues are {{ system?.githubMode === 'LIVE' ? 'created in the connected repository after approval' : 'simulated after approval' }}.
            Email is a local simulator.
          </div>
        }
        <router-outlet />
      </main>
    </div>
  `
})
export class ShellComponent {
  navGroups = [
    {
      id: 'nav-collect',
      label: 'Collect',
      items: [
        { path: '/inbox', label: 'Inbox', exact: false },
        { path: '/customers', label: 'Customers', exact: false }
      ]
    },
    {
      id: 'nav-understand',
      label: 'Understand',
      items: [
        { path: '/dashboard', label: 'Dashboard', exact: true },
        { path: '/insights', label: 'Insights', exact: false },
        { path: '/ai', label: 'AI Workspace', exact: false }
      ]
    },
    {
      id: 'nav-execute',
      label: 'Execute',
      items: [
        { path: '/opportunities', label: 'Opportunities', exact: false },
        { path: '/roadmap', label: 'Roadmap', exact: false }
      ]
    },
    {
      id: 'nav-workspace',
      label: 'Workspace',
      items: [
        { path: '/settings', label: 'Settings', exact: false }
      ]
    }
  ];

  constructor(public auth: AuthService, private router: Router) {}

  get workspace() {
    return this.auth.workspace();
  }

  get system() {
    return this.auth.session()?.system;
  }

  get workspaceName(): string {
    return this.workspace?.name ?? 'Workspace';
  }

  logout(): void {
    this.auth.logout();
    void this.router.navigateByUrl('/login');
  }
}
