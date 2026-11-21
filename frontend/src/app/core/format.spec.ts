import { actionError, errorText, label, lines } from './format';

describe('format', () => {
  it('turns enum names into readable labels', () => {
    expect(label('FEATURE_REQUEST')).toBe('Feature Request');
    expect(label('UNDER_CONSIDERATION')).toBe('Backlog');
    expect(label('RESEARCH')).toBe('Investigation Pending');
    expect(label(null)).toBe('—');
  });

  it('reads the API error message', () => {
    expect(errorText({ error: { message: 'Explicit approval is required before creating an external issue.' } }))
      .toBe('Explicit approval is required before creating an external issue.');
    expect(errorText({})).toContain('failed');
    expect(errorText({ status: 0 })).toContain('connection');
    expect(errorText({ status: 401 })).toContain('Sign in again');
    expect(errorText({ status: 403 })).toContain('permission');
    expect(errorText({ status: 404 })).toContain('could not be found');
    expect(errorText({ status: 429 })).toContain('Too many requests');
    expect(errorText({ status: 500 })).toContain('failed');
  });

  it('keeps a server message and otherwise names the failed action', () => {
    expect(actionError({ error: { message: 'Explicit approval is required before creating an external issue.' } }, 'The score could not be saved. Try again.'))
      .toBe('Explicit approval is required before creating an external issue.');
    expect(actionError({}, 'The score could not be saved. Try again.'))
      .toBe('The score could not be saved. Try again.');
  });

  it('splits textarea lines and drops blanks', () => {
    expect(lines('One\n\n Two ')).toEqual(['One', 'Two']);
  });
});
