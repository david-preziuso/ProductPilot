import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-widget-demo',
  imports: [RouterLink],
  template: `
    <main class="site">
      <header>
        <strong>Northstar Analytics</strong>
        <a routerLink="/login">Product team login</a>
      </header>
      <p class="muted">A sample customer website. The button in the corner is the ProductPilot widget.</p>
      <h1 class="hero">Reports your finance team can actually finish.</h1>
      <p class="lede" style="margin-top:16px">Northstar is fictional. Feedback sent from this page is stored in the ProductPilot demo workspace and shows up in the inbox.</p>
      <div class="grid-3" style="margin-top:32px">
        <article class="card"><h2>Monthly close</h2><p>Pull the numbers, then share them without exporting one file at a time.</p></article>
        <article class="card"><h2>Shared dashboards</h2><p>Give operators a page that loads before the meeting starts.</p></article>
        <article class="card"><h2>Access you can explain</h2><p>Invite a teammate without resetting the whole company.</p></article>
      </div>
    </main>
  `
})
export class WidgetDemoComponent implements OnInit {
  ngOnInit(): void {
    if (document.querySelector('script[data-project-id="pp_demo_northstar"]')) return;
    const script = document.createElement('script');
    script.src = '/widget.js';
    script.dataset['projectId'] = 'pp_demo_northstar';
    script.dataset['api'] = window.location.origin;
    script.dataset['accent'] = '#0e6b52';
    document.body.appendChild(script);
  }
}
