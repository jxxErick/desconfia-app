import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { LearnPage } from './learn.page';

describe('LearnPage', () => {
  it('leads to the scam library', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(LearnPage);
    await fixture.whenStable();

    const links = [...(fixture.nativeElement as HTMLElement).querySelectorAll('a.option')];
    expect(links.map((link) => link.getAttribute('href'))).toEqual(['/aprender/golpes']);
  });
});
