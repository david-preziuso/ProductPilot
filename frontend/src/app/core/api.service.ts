import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { AuthService } from './auth.service';
import {
  ChatAnswer, CreatedMcpToken, CustomerCard, CustomerDetail, FeedbackDetail, FeedbackItem, GeneratedTicket, Insights,
  JiraSettings, JiraStatus, McpToken, Member, OpportunityCard, OpportunityDetail, Page, Prd, ProjectView, RoadmapCard, Session, ThemeCard,
  TicketCard, TicketDetail, Weights
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  constructor(private http: HttpClient, private auth: AuthService) {}

  private path(suffix: string): string {
    const id = this.auth.workspaceId();
    if (!id) throw new Error('Choose a workspace first.');
    return `/api/workspaces/${id}${suffix}`;
  }

  me() { return this.http.get<Session>('/api/auth/me'); }

  workspace() { return this.http.get<{ id: string; name: string; slug: string; demo: boolean; role: string }>(this.path('')); }
  members() { return this.http.get<Member[]>(this.path('/members')); }
  addMember(email: string, role: string) { return this.http.post<Member>(this.path('/members'), { email, role }); }
  project() { return this.http.get<ProjectView>(this.path('/project')); }
  updateProject(body: Partial<ProjectView>) { return this.http.patch<ProjectView>(this.path('/project'), body); }
  weights() { return this.http.get<Weights>(this.path('/priority-weights')); }
  mcpTokens() { return this.http.get<McpToken[]>(this.path('/mcp-tokens')); }
  createMcpToken(name: string, scope: 'READ' | 'DRAFT') { return this.http.post<CreatedMcpToken>(this.path('/mcp-tokens'), { name, scope }); }
  revokeMcpToken(id: string) { return this.http.delete<McpToken>(this.path(`/mcp-tokens/${id}`)); }
  saveWeights(body: Weights) { return this.http.put<Weights>(this.path('/priority-weights'), body); }

  feedback(params: Record<string, string>) {
    return this.http.get<Page<FeedbackItem>>(this.path('/feedback'), { params: this.clean(params) });
  }
  feedbackDetail(id: string) { return this.http.get<FeedbackDetail>(this.path(`/feedback/${id}`)); }
  updateFeedback(id: string, body: Record<string, unknown>) { return this.http.patch<FeedbackDetail>(this.path(`/feedback/${id}`), body); }
  noteFeedback(id: string, body: string) { return this.http.post<FeedbackDetail>(this.path(`/feedback/${id}/notes`), { body }); }
  reanalyze(id: string) { return this.http.post<FeedbackDetail>(this.path(`/feedback/${id}/reanalyze?force=true`), {}); }
  createFeedback(body: Record<string, string>) { return this.http.post<FeedbackDetail>(this.path('/feedback'), body); }
  areas() { return this.http.get<string[]>(this.path('/product-areas')); }
  themes() { return this.http.get<ThemeCard[]>(this.path('/themes')); }
  refreshThemes() { return this.http.post<ThemeCard[]>(this.path('/themes/refresh'), {}); }
  confirmTheme(id: string) { return this.http.post<ThemeCard>(this.path(`/themes/${id}/confirm`), {}); }

  customers(q = '') { return this.http.get<CustomerCard[]>(this.path('/customers'), { params: q ? { q } : {} }); }
  customer(id: string) { return this.http.get<CustomerDetail>(this.path(`/customers/${id}`)); }

  insights(params: Record<string, string>) {
    return this.http.get<Insights>(this.path('/insights'), { params: this.clean(params) });
  }

  opportunities() { return this.http.get<OpportunityCard[]>(this.path('/opportunities')); }
  opportunity(id: string) { return this.http.get<OpportunityDetail>(this.path(`/opportunities/${id}`)); }
  createOpportunity(body: Record<string, unknown>) { return this.http.post<OpportunityDetail>(this.path('/opportunities'), body); }
  updateOpportunity(id: string, body: Record<string, unknown>) { return this.http.patch<OpportunityDetail>(this.path(`/opportunities/${id}`), body); }
  linkFeedback(id: string, feedbackId: string) { return this.http.post<OpportunityDetail>(this.path(`/opportunities/${id}/feedback`), { feedbackId }); }
  unlinkFeedback(id: string, feedbackId: string) { return this.http.delete<void>(this.path(`/opportunities/${id}/feedback/${feedbackId}`)); }
  mergeOpportunities(sourceId: string, targetId: string) { return this.http.post<OpportunityDetail>(this.path('/opportunities/merge'), { sourceId, targetId }); }
  rescore() { return this.http.post<OpportunityCard[]>(this.path('/opportunities/rescore'), {}); }

  roadmap() { return this.http.get<RoadmapCard[]>(this.path('/roadmap')); }
  moveRoadmap(id: string, status: string, position: number) {
    return this.http.patch<RoadmapCard[]>(this.path(`/roadmap/${id}`), { status, position });
  }
  roadmapHistory(id: string) {
    return this.http.get<{ id: string; fromStatus: string; toStatus: string; note: string; createdAt: string }[]>(this.path(`/roadmap/${id}/history`));
  }

  generatePrd(opportunityId: string) { return this.http.post<Prd>(this.path(`/opportunities/${opportunityId}/prd`), {}); }
  savePrd(id: string, content: unknown, changeSummary: string, status: string | null) {
    return this.http.put<Prd>(this.path(`/prds/${id}`), { content, changeSummary, status });
  }
  tickets(prdId: string) { return this.http.get<GeneratedTicket[]>(this.path(`/prds/${prdId}/tickets`)); }
  generateTickets(prdId: string) { return this.http.post<GeneratedTicket[]>(this.path(`/prds/${prdId}/tickets`), {}); }
  updateTicket(id: string, body: Record<string, string>) { return this.http.patch<GeneratedTicket>(this.path(`/generated-tickets/${id}`), body); }
  publishTicket(id: string, confirm: boolean) { return this.http.post<GeneratedTicket>(this.path(`/generated-tickets/${id}/publish`), { confirm }); }

  github() { return this.http.get<{ mode: string; repo: string; oauthAvailable: boolean; message: string }>(this.path('/integrations/github')); }
  connectGithub() { return this.http.post<{ mode: string; authorizeUrl: string; message: string }>(this.path('/integrations/github/connect'), {}); }
  saveRepo(repo: string) { return this.http.put<Record<string, string>>(this.path('/integrations/github'), { repo }); }
  jira() { return this.http.get<JiraStatus>(this.path('/integrations/jira')); }
  saveJira(body: JiraSettings) { return this.http.put<JiraStatus>(this.path('/integrations/jira'), body); }

  supportTickets() { return this.http.get<TicketCard[]>(this.path('/tickets')); }
  ticket(id: string) { return this.http.get<TicketDetail>(this.path(`/tickets/${id}`)); }
  openTicket(subject: string, feedbackId: string, priority: string) {
    return this.http.post<TicketDetail>(this.path('/tickets'), { subject, feedbackId, priority });
  }
  updateTicketStatus(id: string, body: Record<string, unknown>) { return this.http.patch<TicketDetail>(this.path(`/tickets/${id}`), body); }
  ticketNote(id: string, body: string) { return this.http.post<TicketDetail>(this.path(`/tickets/${id}/notes`), { body }); }
  replyToCustomer(id: string, body: string) { return this.http.post<TicketDetail>(this.path(`/tickets/${id}/reply`), { body }); }
  simulateEmail(body: Record<string, string>) { return this.http.post<{ ticketId: string; duplicate: boolean; threaded: boolean }>(this.path('/email/simulate'), body); }

  chat(question: string) { return this.http.post<ChatAnswer>(this.path('/ai/chat'), { question }); }

  private clean(params: Record<string, string>): HttpParams {
    let http = new HttpParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value) http = http.set(key, value);
    });
    return http;
  }
}
