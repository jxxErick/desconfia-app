import { detectKind } from './content-kind';

describe('detectKind', () => {
  it('recognizes a formatted boleto line', () => {
    expect(detectKind('10491.44338 55119.000002 00000.000141 1 25230000093423')).toBe('boleto');
  });

  it('recognizes a utility bill and the digits of the bars', () => {
    expect(detectKind('83620000000-5 66780048100-0 18097565731-3 00158963608-1')).toBe('boleto');
    expect(detectKind('1'.repeat(44))).toBe('boleto');
  });

  it('does not take 48 digits that do not start with 8 as a boleto', () => {
    expect(detectKind('9'.repeat(48))).toBe('message');
  });

  it('recognizes a Pix copia e cola', () => {
    expect(
      detectKind(
        '00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-4266554400005204000053039865802BR',
      ),
    ).toBe('pix');
  });

  it('recognizes links with and without the scheme', () => {
    expect(detectKind('https://itau-seguranca-app.com/login')).toBe('link');
    expect(detectKind('correios-taxa.com/rastreio')).toBe('link');
  });

  it('treats everything else as a message', () => {
    expect(detectKind('Oi mãe, troquei de número')).toBe('message');
  });

  it('ignores blank text', () => {
    expect(detectKind('   ')).toBe('empty');
  });
});
