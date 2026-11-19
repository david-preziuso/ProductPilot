import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { authGuard } from './auth.guard';
import { AuthService } from './auth.service';

describe('authGuard', () => {
  it('sends an anonymous visitor to the login page', () => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient()] });
    const result = TestBed.runInInjectionContext(() => authGuard({} as never, {} as never));
    const serialized = TestBed.inject(Router).serializeUrl(result as UrlTree);
    expect(serialized).toBe('/login');
  });

  it('allows a stored session through', () => {
    localStorage.setItem('pp.token', 'token');
    localStorage.setItem('pp.session', JSON.stringify({
      token: 'token',
      user: { id: '1', email: 'a@b.co', fullName: 'A' },
      workspaces: [],
      system: { aiMode: 'DEMO', githubMode: 'DEMO', emailMode: 'SIMULATOR' }
    }));
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), AuthService] });
    const result = TestBed.runInInjectionContext(() => authGuard({} as never, {} as never));
    expect(result).toBeTrue();
    localStorage.clear();
  });
});
