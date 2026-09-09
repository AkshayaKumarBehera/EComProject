import { TestBed } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { describe, it, expect } from 'vitest';
import { ResponsiveMediaComponent } from './responsive-media';

/**
 * Arranges pre-resolved URLs into a real `<picture>` — never builds one
 * itself, which is the whole reason this component exists rather than a
 * bare `<img [src]>` scattered across every page that shows a photo.
 */
describe('responsive media', () => {

  const build = async (variantUrls: Record<string, string>) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
    const fixture = TestBed.createComponent(ResponsiveMediaComponent);
    fixture.componentRef.setInput('variantUrls', variantUrls);
    fixture.componentRef.setInput('alt', 'Navy kurta');
    await fixture.whenStable();
    return fixture;
  };

  const el = (fixture: { nativeElement: HTMLElement }) => fixture.nativeElement;

  it('uses each resolved size for its own breakpoint, never building a URL itself', async () => {
    const fixture = await build({
      small: 'https://cdn.example.com/media/small/a.jpg',
      medium: 'https://cdn.example.com/media/medium/a.jpg',
      large: 'https://cdn.example.com/media/large/a.jpg',
      original: 'https://cdn.example.com/media/original/a.jpg',
    });

    const sources = [...el(fixture).querySelectorAll('source')];
    expect(sources.find(s => s.media === '(min-width: 1024px)')?.srcset)
      .toBe('https://cdn.example.com/media/large/a.jpg');
    expect(sources.find(s => s.media === '(min-width: 640px)')?.srcset)
      .toBe('https://cdn.example.com/media/medium/a.jpg');
    expect(el(fixture).querySelector('img')?.src).toBe('https://cdn.example.com/media/small/a.jpg');
  });

  it('falls back to the original for a size that has not been generated yet', async () => {
    const fixture = await build({ original: 'https://cdn.example.com/media/original/a.jpg' });

    const sources = [...el(fixture).querySelectorAll('source')];
    expect(sources.every(s => s.srcset === 'https://cdn.example.com/media/original/a.jpg')).toBe(true);
    expect(el(fixture).querySelector('img')?.src).toBe('https://cdn.example.com/media/original/a.jpg');
  });

  it('carries alt text and explicit dimensions through to the rendered img', async () => {
    const fixture = await build({ original: 'https://cdn.example.com/media/original/a.jpg' });
    fixture.componentRef.setInput('width', 720);
    fixture.componentRef.setInput('height', 960);
    await fixture.whenStable();

    const img = el(fixture).querySelector('img')!;
    expect(img.alt).toBe('Navy kurta');
    expect(img.getAttribute('width')).toBe('720');
    expect(img.getAttribute('height')).toBe('960');
  });
});
