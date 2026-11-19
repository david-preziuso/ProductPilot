import { Component } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { errorText } from '../core/format';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="auth">
      <div class="auth-story">
        <div>
          <div class="mark">P</div>
          <h1>Turn feedback into the next thing you build.</h1>
        </div>
        <p>ProductPilot keeps customer evidence, support, and the roadmap in one workspace.</p>
      </div>
      <div class="auth-panel">
        <form class="auth-card" [formGroup]="form" (ngSubmit)="submit()">
          <h2>Sign in</h2>
          <p class="muted">Demo workspace: demo&#64;productpilot.dev / Demo1234!</p>
          <label class="field"><span>Email</span><input formControlName="email" type="email" autocomplete="username"></label>
          <label class="field"><span>Password</span><input formControlName="password" type="password" autocomplete="current-password"></label>
          @if (error) { <p class="notice" role="alert">{{ error }}</p> }
          <button class="btn primary" type="submit" [disabled]="form.invalid || busy">Sign in</button>
          <a routerLink="/register">Create a workspace</a>
          <a routerLink="/try/northstar">Open the sample customer site</a>
        </form>
      </div>
    </section>
  `
})
export class LoginComponent {
  busy = false;
  error = '';
  form;

  constructor(private fb: FormBuilder, private auth: AuthService, private router: Router) {
    this.form = this.fb.nonNullable.group({
      email: ['demo@productpilot.dev', [Validators.required, Validators.email]],
      password: ['Demo1234!', [Validators.required]]
    });
  }

  submit(): void {
    if (this.form.invalid) return;
    this.busy = true;
    this.error = '';
    const value = this.form.getRawValue();
    this.auth.login(value.email, value.password).subscribe({
      next: () => void this.router.navigateByUrl('/dashboard'),
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }
}
