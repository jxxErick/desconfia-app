import { MAX_FILE_BYTES, addFiles, isPdfFile, problemWith, sizeLabel } from './attachments';

function file(name: string, type: string, size = 1000, lastModified = 1): File {
  const result = new File(['x'], name, { type, lastModified });
  Object.defineProperty(result, 'size', { value: size });
  return result;
}

describe('problemWith', () => {
  it('takes prints, photos and PDFs', () => {
    expect(problemWith(file('print.png', 'image/png'))).toBeNull();
    expect(problemWith(file('foto.jpg', 'image/jpeg'))).toBeNull();
    expect(problemWith(file('print.webp', 'image/webp'))).toBeNull();
    expect(problemWith(file('boleto.pdf', 'application/pdf'))).toBeNull();
  });

  it('goes by the name when the phone sends no type', () => {
    expect(problemWith(file('boleto.PDF', ''))).toBeNull();
    expect(problemWith(file('notas.txt', ''))).toContain('não é um print, uma foto nem um PDF');
  });

  it('says what is wrong with the file', () => {
    expect(problemWith(file('video.mp4', 'video/mp4'))).toBe(
      'O arquivo "video.mp4" não é um print, uma foto nem um PDF. Mande uma imagem (JPG, PNG ou WebP) ou um PDF.',
    );
    expect(problemWith(file('vazio.png', 'image/png', 0))).toBe(
      'O arquivo "vazio.png" está vazio.',
    );
    expect(problemWith(file('enorme.jpg', 'image/jpeg', MAX_FILE_BYTES + 1))).toBe(
      'O arquivo "enorme.jpg" passa de 10 MB.',
    );
  });
});

describe('addFiles', () => {
  it('keeps the good files and tells the first problem', () => {
    const picked = [
      file('1.png', 'image/png'),
      file('notas.txt', 'text/plain'),
      file('2.jpg', 'image/jpeg'),
      file('3.pdf', 'application/pdf'),
      file('4.webp', 'image/webp'),
    ];

    const { files, problem } = addFiles([], picked);

    expect(files.map((kept) => kept.name)).toEqual(['1.png', '2.jpg', '3.pdf']);
    expect(problem).toContain('"notas.txt"');
  });

  it('stops at three files', () => {
    const current = [file('1.png', 'image/png'), file('2.png', 'image/png', 2000)];

    const { files, problem } = addFiles(current, [
      file('3.png', 'image/png', 3000),
      file('4.png', 'image/png', 4000),
    ]);

    expect(files).toHaveLength(3);
    expect(problem).toBe('Mande no máximo 3 arquivos por vez.');
  });

  it('does not add the same file twice', () => {
    const print = file('print.png', 'image/png');

    const { files, problem } = addFiles([print], [file('print.png', 'image/png')]);

    expect(files).toEqual([print]);
    expect(problem).toBeNull();
  });
});

describe('file helpers', () => {
  it('writes sizes the Brazilian way', () => {
    expect(sizeLabel(300)).toBe('1 KB');
    expect(sizeLabel(850 * 1024)).toBe('850 KB');
    expect(sizeLabel(2.44 * 1024 * 1024)).toBe('2,4 MB');
  });

  it('knows a PDF by its type or its name', () => {
    expect(isPdfFile(file('boleto.pdf', 'application/pdf'))).toBe(true);
    expect(isPdfFile(file('boleto.pdf', ''))).toBe(true);
    expect(isPdfFile(file('print.png', 'image/png'))).toBe(false);
  });
});
