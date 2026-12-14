// Habilita JIT para tests de Angular 21 en Vitest (sin zone.js)
import '@angular/compiler';
import { getTestBed } from '@angular/core/testing';
import { BrowserTestingModule, platformBrowserTesting } from '@angular/platform-browser/testing';
import { ɵresolveComponentResources as resolveComponentResources } from '@angular/core';

getTestBed().initTestEnvironment(
  BrowserTestingModule,
  platformBrowserTesting(),
  { teardown: { destroyAfterEach: true } }
);

// Precarga los recursos de templateUrl/styleUrl antes de cada test (sin red)
beforeEach(() => resolveComponentResources(() =>
  Promise.resolve({ text: () => Promise.resolve('') } as Response)
));
