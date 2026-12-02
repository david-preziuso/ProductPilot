import { Component, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { JiraStatus, McpToken, Member, ProjectView, Weights } from '../core/models';
import { actionError, errorText } from '../core/format';

@Component({
  selector: 'app-settings',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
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
        <article class="card stack mcp">
          <h2>Connect an AI assistant (MCP)</h2>
          <p class="muted">
            Let Claude or another MCP client read this workspace: feedback, insights, opportunities and PRDs.
            Each token covers only this workspace and never returns customer email addresses. Draft access also
            lets an assistant propose opportunities and draft PRDs for you to review; it can never approve, publish,
            or delete anything.
          </p>
          <form [formGroup]="mcpForm" (ngSubmit)="createMcpToken()" class="row">
            <input formControlName="name" maxlength="80" placeholder="e.g. Claude Code on my laptop" aria-label="Token name">
            <select formControlName="scope" aria-label="Token access">
              <option value="READ">Read only</option>
              <option value="DRAFT">Read + create drafts</option>
            </select>
            <button class="btn" type="submit" [disabled]="busy || !mcpForm.valid">Create token</button>
          </form>
          @if (newSecret) {
            <div class="secret stack" role="status">
              <strong>Copy this token now. It won't be shown again.</strong>
              <div class="row">
                <code class="token">{{ newSecret }}</code>
                <button class="btn" type="button" (click)="copy(newSecret)">Copy</button>
              </div>
              <p class="muted">Connect Claude Code:</p>
              <pre>{{ claudeCodeCommand }}</pre>
              <p class="muted">Any other MCP client: server URL {{ mcpUrl }} with header Authorization: Bearer &lt;token&gt;.</p>
              <button class="btn" type="button" (click)="newSecret = ''">Done</button>
            </div>
          }
          @for (token of mcpTokens; track token.id) {
            <div class="row token-row">
              <span>
                <strong>{{ token.name }}</strong> · <code>{{ token.preview }}</code> · {{ token.scope === 'DRAFT' ? 'Read + drafts' : 'Read only' }}<br>
                <span class="muted">
                  Created {{ token.createdAt | date: 'mediumDate' }} ·
                  @if (!token.active) { Revoked }
                  @else if (token.lastUsedAt) { Last used {{ token.lastUsedAt | date: 'medium' }} }
                  @else { Never used }
                </span>
              </span>
              @if (token.active) {
                <button class="btn" type="button" (click)="revokeMcpToken(token)" [disabled]="busy">Revoke</button>
              }
            </div>
          } @empty {
            <p class="muted">No tokens yet.</p>
          }
        </article>
        <form class="card stack" [formGroup]="jiraForm" (ngSubmit)="saveJira()">
          <h2>Jira</h2>
          <p class="muted">
            Send approved tickets to your team's Jira board instead of GitHub. Uses an Atlassian API token, which works on
            every Jira plan including Free. Tickets are only created after someone checks the approval box.
          </p>
          @if (jiraStatus) { <p>{{ jiraStatus.message }} <span class="muted">Mode: {{ jiraStatus.mode }}</span></p> }
          <label class="row"><input type="checkbox" formControlName="enabled"> Send approved tickets to Jira</label>
          <label class="field"><span>Jira site</span><input formControlName="baseUrl" placeholder="https://your-team.atlassian.net"></label>
          <label class="field"><span>Atlassian account email</span><input formControlName="email" type="email"></label>
          <label class="field">
            <span>API token</span>
            <input formControlName="apiToken" type="password" autocomplete="off"
                   [placeholder]="jiraStatus?.hasApiToken ? 'Saved. Leave blank to keep it.' : 'Create one at id.atlassian.com'">
          </label>
          <div class="form-grid">
            <label class="field"><span>Project key</span><input formControlName="projectKey" placeholder="ENG"></label>
            <label class="field"><span>Issue type</span><input formControlName="issueType" placeholder="Task"></label>
          </div>
          <button class="btn" type="submit" [disabled]="busy">Save Jira settings</button>
          <p class="muted">Only workspace owners can change this. The API token is never shown again after you save it.</p>
        </form>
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
  styles: [`
    pre { white-space: pre-wrap; background: var(--inset); padding: 12px; border-radius: 12px; }
    .mcp .secret { border: 1px solid var(--line, #d9d3c7); border-radius: 12px; padding: 12px; }
    .mcp .token { overflow-wrap: anywhere; background: var(--inset); padding: 6px 8px; border-radius: 8px; flex: 1; }
    .mcp .token-row { justify-content: space-between; align-items: center; gap: 12px; }
  `]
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
  mcpForm;
  jiraForm;
  jiraStatus: JiraStatus | null = null;
  mcpTokens: McpToken[] = [];
  newSecret = '';
  readonly mcpUrl = `${window.location.origin}/mcp`;

  get claudeCodeCommand(): string {
    return `claude mcp add --transport http productpilot ${this.mcpUrl} --header "Authorization: Bearer ${this.newSecret}"`;
  }

  constructor(private api: ApiService, private fb: FormBuilder, private route: ActivatedRoute) {
    this.weights = this.fb.nonNullable.group({ customers: 25, frequency: 20, urgency: 20, alignment: 15, impact: 10, effort: 10 });
    this.projectForm = this.fb.nonNullable.group({ allowedDomains: '', accentColor: '#0e6b52' });
    this.member = this.fb.nonNullable.group({ email: ['', Validators.email], role: 'MEMBER' });
    this.github = this.fb.nonNullable.group({ repo: '' });
    this.jiraForm = this.fb.nonNullable.group({
      enabled: false, baseUrl: '', email: '', apiToken: '', projectKey: '', issueType: 'Task'
    });
    this.mcpForm = this.fb.nonNullable.group({
      name: ['', [Validators.required, Validators.maxLength(80)]],
      scope: this.fb.nonNullable.control<'READ' | 'DRAFT'>('READ')
    });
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
    this.api.mcpTokens().subscribe({ next: (tokens) => this.mcpTokens = tokens });
    this.api.jira().subscribe({ next: (status) => this.applyJira(status) });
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

  createMcpToken(): void {
    if (this.busy || !this.mcpForm.valid) return;
    this.busy = true;
    const value = this.mcpForm.getRawValue();
    this.api.createMcpToken(value.name.trim(), value.scope).subscribe({
      next: (created) => {
        this.busy = false;
        this.error = '';
        this.message = '';
        this.newSecret = created.secret;
        this.mcpTokens = [created.token, ...this.mcpTokens];
        this.mcpForm.reset({ name: '', scope: 'READ' });
      },
      error: (err) => { this.busy = false; this.message = ''; this.error = actionError(err, 'The token could not be created. Try again.'); }
    });
  }

  revokeMcpToken(token: McpToken): void {
    if (this.busy) return;
    if (!window.confirm(`Revoke "${token.name}"? Any assistant using it loses access immediately.`)) return;
    this.busy = true;
    this.api.revokeMcpToken(token.id).subscribe({
      next: (revoked) => {
        this.busy = false;
        this.error = '';
        this.message = `"${revoked.name}" was revoked.`;
        this.mcpTokens = this.mcpTokens.map((item) => item.id === revoked.id ? revoked : item);
      },
      error: (err) => { this.busy = false; this.message = ''; this.error = actionError(err, 'The token could not be revoked. Try again.'); }
    });
  }

  copy(value: string): void {
    navigator.clipboard?.writeText(value).then(
      () => this.message = 'Copied to clipboard.',
      () => this.error = 'Copy failed. Select the token and copy it manually.'
    );
  }

  saveJira(): void {
    if (this.busy) return;
    this.busy = true;
    this.api.saveJira(this.jiraForm.getRawValue()).subscribe({
      next: (status) => {
        this.busy = false;
        this.error = '';
        this.applyJira(status);
        this.message = status.enabled ? 'Jira settings saved. Approved tickets will go to Jira.' : 'Jira settings saved. Approved tickets will go to GitHub.';
      },
      error: (err) => { this.busy = false; this.message = ''; this.error = actionError(err, 'The Jira settings could not be saved. Check the values and try again.'); }
    });
  }

  private applyJira(status: JiraStatus): void {
    this.jiraStatus = status;
    this.jiraForm.patchValue({
      enabled: status.enabled, baseUrl: status.baseUrl, email: status.email, apiToken: '',
      projectKey: status.projectKey, issueType: status.issueType || 'Task'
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
