import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs';
import { Session } from './models';

const TOKEN = 'pp.token';
const SESSION = 'pp.session';
const WORKSPACE = 'pp.workspace';

@Injectable({ providedIn: 'root' })
export class AuthService {
  session = signal<Session | null>(this.read());
  workspaceId = signal<string | null>(localStorage.getItem(WORKSPACE));

  constructor(private http: HttpClient) {}

  login(email: string, password: string) {
    return this.http.post<Session>('/api/auth/login', { email, password }).pipe(tap((session) => this.persist(session)));
  }

  register(fullName: string, email: string, password: string) {
    return this.http.post<Session>('/api/auth/register', { fullName, email, password }).pipe(tap((session) => this.persist(session)));
  }

  logout(): void {
    localStorage.removeItem(TOKEN);
    localStorage.removeItem(SESSION);
    localStorage.removeItem(WORKSPACE);
    this.session.set(null);
    this.workspaceId.set(null);
  }

  token(): string | null {
    return localStorage.getItem(TOKEN);
  }

  workspace() {
    const session = this.session();
    if (!session) return null;
    return session.workspaces.find((item) => item.id === this.workspaceId()) ?? session.workspaces[0] ?? null;
  }

  private persist(session: Session): void {
    localStorage.setItem(TOKEN, session.token);
    localStorage.setItem(SESSION, JSON.stringify(session));
    const current = localStorage.getItem(WORKSPACE);
    const chosen = session.workspaces.find((item) => item.id === current) ?? session.workspaces[0];
    if (chosen) {
      localStorage.setItem(WORKSPACE, chosen.id);
      this.workspaceId.set(chosen.id);
    }
    this.session.set(session);
  }

  private read(): Session | null {
    const raw = localStorage.getItem(SESSION);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as Session;
    } catch {
      return null;
    }
  }
}
