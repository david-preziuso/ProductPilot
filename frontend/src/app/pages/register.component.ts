import { Component } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { errorText } from '../core/format';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="auth">
      <div class="auth-story">
        <h1>A workspace for one startup.</h1>
        <p>Your customers, feedback, and roadmap stay separate from every other workspace.</p>
      </div>
      <div class="auth-panel">
        <form class="auth-card" [formGroup]="form" (ngSubmit)="submit()">
          <h2>Create your workspace</h2>
          <label class="field"><span>Name</span><input formControlName="fullName" autocomplete="name"></label>
          <label class="field"><span>Email</span><input formControlName="email" type="email" autocomplete="username"></label>
          <label class="field"><span>Password</span><input formControlName="password" type="password" autocomplete="new-password"></label>
          <p class="muted">Use at least 8 characters, including a letter and a number.</p>
          @if (error) { <p class="notice" role="alert">{{ error }}</p> }
          <button class="btn primary" type="submit" [disabled]="form.invalid || busy">Create workspace</button>
          <a routerLink="/login">I already have an account</a>
        </form>
      </div>
    </section>
  `
})
export class RegisterComponent {
  busy = false;
  error = '';
  form;

  constructor(private fb: FormBuilder, private auth: AuthService, private router: Router) {
    this.form = this.fb.nonNullable.group({
      fullName: ['', [Validators.required, Validators.maxLength(120)]],
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(8)]]
    });
  }

  submit(): void {
    if (this.form.invalid) return;
    this.busy = true;
    const value = this.form.getRawValue();
    this.auth.register(value.fullName, value.email, value.password).subscribe({
      next: () => void this.router.navigateByUrl('/dashboard'),
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }
}
