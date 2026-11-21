import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { Member, ProjectView, Weights } from '../core/models';
import { actionError, errorText } from '../core/format';

@Component({
  selector: 'app-settings',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Settings</h1>
          <p>Workspace access, scoring weights, the public widget, and the local email and GitHub adapters.</p>
        </div>
      </header>
      @if (error) { <p class="notice" role="alert">{{ error }}</p> }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      <div class="grid-2">
        <form class="card stack" [formGroup]="weights" (ngSubmit)="saveWeights()">
          <h2>Priority weights</h2>
          <p class="muted">The score is calculated in backend code. Missing inputs are excluded, not treated as zero.</p>
          @for (field of weightFields; track field) {
            <label class="field"><span>{{ field }}</span><input [formControlName]="field" type="number" min="0" max="100"></label>
          }
          <button class="btn primary" type="submit" [disabled]="busy">Save weights and rescore</button>
        </form>
        <form class="card stack" [formGroup]="projectForm" (ngSubmit)="saveProject()">
          <h2>Feedback widget</h2>
          @if (project) {
            <p class="muted">Public project id {{ project.publicId }}. The script contains no private credentials.</p>
            <pre>{{ snippet }}</pre>
            <a routerLink="/try/northstar">Preview the sample site</a>
          }
          <label class="field"><span>Allowed domains</span><input formControlName="allowedDomains" placeholder="localhost, example.com"></label>
          <label class="field"><span>Accent color</span><input formControlName="accentColor"></label>
          <button class="btn" type="submit" [disabled]="busy">Save widget settings</button>
        </form>
        <article class="card stack">
          <h2>Members</h2>
          @for (member of members; track member.userId) { <p>{{ member.fullName }} · {{ member.email }} · {{ member.role }}</p> }
          <form [formGroup]="member" (ngSubmit)="addMember()" class="form-grid">
            <label class="field"><span>Existing user email</span><input formControlName="email" type="email"></label>
            <label class="field"><span>Role</span><select formControlName="role"><option value="MEMBER">Member</option><option value="OWNER">Owner</option></select></label>
            <button class="btn" type="submit" [disabled]="busy">Add member</button>
          </form>
          <p class="muted">The person must already have a ProductPilot account.</p>
        </article>
        <article class="card stack">
          <h2>GitHub issues</h2>
          <p>{{ githubMessage }}</p>
          <p class="muted">Mode: {{ githubMode }} · Repository: {{ repo }}</p>
          <form [formGroup]="github" (ngSubmit)="saveRepo()" class="row">
            <input formControlName="repo" placeholder="owner/name" aria-label="GitHub repository">
            <button class="btn" type="submit" [disabled]="busy">Save repository</button>
          </form>
          <button class="btn" type="button" (click)="connect()">Start GitHub authorization</button>
        </article>
        <form class="card stack" [formGroup]="email" (ngSubmit)="simulate()">
          <h2>Email simulator</h2>
          <p class="muted">This signs a local webhook payload. It does not deliver real email.</p>
          <label class="field"><span>From name</span><input formControlName="fromName"></label>
          <label class="field"><span>From email</span><input formControlName="fromEmail" type="email"></label>
          <label class="field"><span>Subject</span><input formControlName="subject"></label>
          <label class="field"><span>Message id</span><input formControlName="externalMessageId"></label>
          <label class="field"><span>Thread id</span><input formControlName="threadId"></label>
          <label class="field"><span>Body</span><textarea formControlName="body"></textarea></label>
          <button class="btn" type="submit" [disabled]="busy">Ingest simulated email</button>
        </form>
      </div>
    </section>
  `,
  styles: [`pre { white-space: pre-wrap; background: var(--inset); padding: 12px; border-radius: 12px; }`]
})
export class SettingsComponent implements OnInit {
  members: Member[] = [];
  project: ProjectView | null = null;
  snippet = '';
  githubMessage = '';
  githubMode = 'DEMO';
  repo = '';
  error = '';
  message = '';
  busy = false;
  weightFields: (keyof Weights)[] = ['customers', 'frequency', 'urgency', 'alignment', 'impact', 'effort'];
  weights;
  projectForm;
  member;
  github;
  email;

  constructor(private api: ApiService, private fb: FormBuilder, private route: ActivatedRoute) {
    this.weights = this.fb.nonNullable.group({ customers: 25, frequency: 20, urgency: 20, alignment: 15, impact: 10, effort: 10 });
    this.projectForm = this.fb.nonNullable.group({ allowedDomains: '', accentColor: '#0e6b52' });
    this.member = this.fb.nonNullable.group({ email: ['', Validators.email], role: 'MEMBER' });
    this.github = this.fb.nonNullable.group({ repo: '' });
    this.email = this.fb.nonNullable.group({
      fromName: 'Maya Chen', fromEmail: 'maya@lumenhq.com', subject: 'Export is still one report at a time',
      externalMessageId: `sim-${Date.now()}`, threadId: '', body: 'Please add a way to download every monthly report at once. Doing them one by one takes the whole morning.'
    });
  }

  ngOnInit(): void {
    const flag = this.route.snapshot.queryParamMap.get('github');
    if (flag === 'connected') this.message = 'GitHub authorization completed.';
    if (flag === 'error') this.error = 'GitHub authorization did not complete.';
    this.api.weights().subscribe({ next: (weights) => this.weights.patchValue(weights) });
    this.api.members().subscribe({ next: (members) => this.members = members });
    this.api.project().subscribe({
      next: (project) => {
        this.project = project;
        this.projectForm.patchValue({ allowedDomains: project.allowedDomains || '', accentColor: project.accentColor || '#0e6b52' });
        const origin = window.location.origin;
        this.snippet = `<script src="${origin}/widget.js" data-project-id="${project.publicId}" data-api="${origin}"></script>`;
      }
    });
    this.api.github().subscribe({
      next: (status) => {
        this.githubMode = status.mode;
        this.repo = status.repo;
        this.githubMessage = status.message;
        this.github.patchValue({ repo: status.repo });
      }
    });
  }

  saveWeights(): void {
    if (this.busy) return;
    this.busy = true;
    this.api.saveWeights(this.weights.getRawValue()).subscribe({
      next: () => { this.busy = false; this.error = ''; this.message = 'Weights saved. Opportunities were rescored.'; },
      error: (err) => { this.busy = false; this.message = ''; this.error = actionError(err, 'The weights could not be saved. Try again.'); }
    });
  }

  saveProject(): void {
    if (this.busy) return;
    this.busy = true;
    this.api.updateProject(this.projectForm.getRawValue()).subscribe({
      next: (project) => { this.busy = false; this.project = project; this.error = ''; this.message = 'Widget settings saved.'; },
      error: (err) => { this.busy = false; this.message = ''; this.error = actionError(err, 'The widget settings could not be saved. Try again.'); }
    });
  }

  addMember(): void {
    if (this.busy) return;
    this.busy = true;
    const value = this.member.getRawValue();
    this.api.addMember(value.email, value.role).subscribe({
      next: (member) => { this.busy = false; this.members = [...this.members, member]; this.message = `${member.fullName} can access this workspace.`; },
      error: (err) => { this.busy = false; this.error = errorText(err); }
    });
  }

  saveRepo(): void {
    if (this.busy) return;
    this.busy = true;
    this.api.saveRepo(this.github.getRawValue().repo).subscribe({
      next: () => { this.busy = false; this.error = ''; this.message = 'Repository saved. Issues stay simulated until a token is connected.'; },
      error: (err) => { this.busy = false; this.message = ''; this.error = actionError(err, 'The repository could not be saved. Try again.'); }
    });
  }

  connect(): void {
    this.api.connectGithub().subscribe({
      next: (result) => {
        if (result.authorizeUrl) window.location.href = result.authorizeUrl;
        else this.githubMessage = result.message;
      },
      error: (err) => this.error = errorText(err)
    });
  }

  simulate(): void {
    if (this.busy) return;
    this.busy = true;
    const value = this.email.getRawValue();
    this.api.simulateEmail(value).subscribe({
      next: (result) => { this.busy = false; this.message = result.duplicate ? 'That message id was already ingested.' : `Ticket ${result.ticketId} is in the inbox.`; },
      error: (err) => { this.busy = false; this.error = errorText(err); }
    });
  }
}
