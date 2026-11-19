import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/auth.guard';
import { ShellComponent } from './layout/shell.component';
import { LoginComponent } from './pages/login.component';
import { RegisterComponent } from './pages/register.component';
import { DashboardComponent } from './pages/dashboard.component';
import { InboxComponent } from './pages/inbox.component';
import { FeedbackDetailComponent } from './pages/feedback-detail.component';
import { TicketDetailComponent } from './pages/ticket-detail.component';
import { CustomersComponent } from './pages/customers.component';
import { CustomerDetailComponent } from './pages/customer-detail.component';
import { InsightsComponent } from './pages/insights.component';
import { OpportunitiesComponent } from './pages/opportunities.component';
import { OpportunityDetailComponent } from './pages/opportunity-detail.component';
import { PrdComponent } from './pages/prd.component';
import { RoadmapComponent } from './pages/roadmap.component';
import { AiComponent } from './pages/ai.component';
import { SettingsComponent } from './pages/settings.component';
import { WidgetDemoComponent } from './pages/widget-demo.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, canActivate: [guestGuard] },
  { path: 'register', component: RegisterComponent, canActivate: [guestGuard] },
  { path: 'try/northstar', component: WidgetDemoComponent },
  {
    path: '',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: DashboardComponent },
      { path: 'inbox', component: InboxComponent },
      { path: 'inbox/:id', component: FeedbackDetailComponent },
      { path: 'tickets/:id', component: TicketDetailComponent },
      { path: 'customers', component: CustomersComponent },
      { path: 'customers/:id', component: CustomerDetailComponent },
      { path: 'insights', component: InsightsComponent },
      { path: 'opportunities', component: OpportunitiesComponent },
      { path: 'opportunities/:id', component: OpportunityDetailComponent },
      { path: 'opportunities/:id/prd', component: PrdComponent },
      { path: 'roadmap', component: RoadmapComponent },
      { path: 'ai', component: AiComponent },
      { path: 'settings', component: SettingsComponent }
    ]
  },
  { path: '**', redirectTo: 'dashboard' }
];
