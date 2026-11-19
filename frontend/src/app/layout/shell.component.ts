import { Component } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="shell">
      <aside class="sidebar">
        <div class="brand">
          <div class="mark">P</div>
          <div>
            <strong>ProductPilot</strong>
            <span>{{ workspaceName }}</span>
          </div>
        </div>
        <nav class="nav" aria-label="Primary">
          @for (item of nav; track item.path) {
            <a [routerLink]="item.path" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: item.exact }">{{ item.label }}</a>
          }
        </nav>
        <footer>
          <div>{{ auth.session()?.user?.fullName }}</div>
          <button type="button" (click)="logout()">Sign out</button>
        </footer>
      </aside>
      <div class="main">
        @if (workspace) {
          <div class="banner">
            @if (workspace.demo) { Northstar is a synthetic demo workspace. }
            AI {{ system?.aiMode === 'LIVE' ? 'uses the configured model' : 'classification and similarity are simulated' }}.
            GitHub issues are {{ system?.githubMode === 'LIVE' ? 'created in the connected repository after approval' : 'simulated after approval' }}.
            Email is a local simulator.
          </div>
        }
        <router-outlet />
      </div>
    </div>
  `
})
export class ShellComponent {
  nav = [
    { path: '/dashboard', label: 'Dashboard', exact: true },
    { path: '/inbox', label: 'Inbox', exact: false },
    { path: '/customers', label: 'Customers', exact: false },
    { path: '/insights', label: 'Insights', exact: false },
    { path: '/opportunities', label: 'Opportunities', exact: false },
    { path: '/roadmap', label: 'Roadmap', exact: false },
    { path: '/ai', label: 'AI Workspace', exact: false },
    { path: '/settings', label: 'Settings', exact: false }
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
