import { Component } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { ChatAnswer } from '../core/models';
import { errorText } from '../core/format';

@Component({
  selector: 'app-ai',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>AI workspace</h1>
          <p>Answers are written from this workspace's stored feedback, themes, and opportunities. Citations link back to the original records.</p>
        </div>
      </header>
      <div class="chat">
        <aside class="card stack">
          <h2>Ask about this workspace</h2>
          @for (prompt of prompts; track prompt) {
            <button class="btn" type="button" (click)="ask(prompt)">{{ prompt }}</button>
          }
        </aside>
        <div class="stack">
          <form class="card stack" (ngSubmit)="ask(question.value)">
            <label class="field"><span>Question</span><textarea [formControl]="question"></textarea></label>
            <button class="btn primary" type="submit" [disabled]="busy || !question.value.trim()">Ask</button>
          </form>
          @if (error) { <p class="notice" role="alert">{{ error }}</p> }
          @if (answer) {
            <article class="bubble">
              <span class="pill warn">Grounded summary · {{ answer.demo ? 'not a live model call' : 'model assisted' }}</span>
              <p style="margin-top:12px">{{ answer.answer }}</p>
            </article>
            <article class="card">
              <h2>Sources</h2>
              @for (cite of answer.citations; track cite.feedbackId) {
                <p class="quote"><a [routerLink]="['/inbox', cite.feedbackId]">{{ cite.title }}</a> · {{ cite.customerName }}<br>{{ cite.excerpt }}</p>
              }
              @if (!answer.citations.length) { <p class="muted">No matching feedback records.</p> }
              @for (item of answer.uncertainty; track item) { <p class="muted">{{ item }}</p> }
            </article>
          }
        </div>
      </div>
    </section>
  `
})
export class AiComponent {
  prompts = [
    'What are our biggest customer complaints?',
    'Which features have been requested by the most customers?',
    'What should we prioritize next quarter?',
    'Why is bulk export a high-priority opportunity?',
    'Which feature requests have increased recently?',
    'What are our customers asking for that we haven\'t addressed?'
  ];
  question = new FormControl('', { nonNullable: true });
  answer: ChatAnswer | null = null;
  busy = false;
  error = '';

  constructor(private api: ApiService) {}

  ask(value: string): void {
    const question = value.trim();
    if (!question) return;
    this.question.setValue(question);
    this.busy = true;
    this.error = '';
    this.api.chat(question).subscribe({
      next: (answer) => { this.answer = answer; this.busy = false; },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }
}
