import { errorText, label, lines } from './format';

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
  });

  it('splits textarea lines and drops blanks', () => {
    expect(lines('One\n\n Two ')).toEqual(['One', 'Two']);
  });
});
