import { TestBed } from '@angular/core/testing';
import { FirmaBadgeComponent } from './firma-badge.component';

describe('FirmaBadgeComponent', () => {
  it('sin firma: clase gris, icono pregunta, label "Sin firma"', () => {
    const comp = TestBed.createComponent(FirmaBadgeComponent).componentInstance;
    expect(comp.badgeClass()).toBe('firma-sin-firma');
    expect(comp.badgeIcon()).toBe('pi-question-circle');
    expect(comp.badgeLabel()).toBe('Sin firma');
  });

  it('firma válida: clase verde, icono verified', () => {
    const fixture = TestBed.createComponent(FirmaBadgeComponent);
    const comp = fixture.componentInstance;
    fixture.componentRef.setInput('firma', {
      valida: true, motivo: 'OK',
      firmanteNombre: 'Dr. Lopez', firmanteCmp: '12345',
      firmanteEstablecimiento: 'POSTA0001',
      certificadoValidoHasta: '2027-01-01', certificadoSerial: 'SN001'
    });
    expect(comp.badgeClass()).toBe('firma-valida');
    expect(comp.badgeIcon()).toBe('pi-verified');
    expect(comp.badgeLabel()).toContain('Dr. Lopez');
    expect(comp.badgeLabel()).toContain('12345');
  });

  it('firma inválida: clase roja, label "Firma inválida"', () => {
    const fixture = TestBed.createComponent(FirmaBadgeComponent);
    const comp = fixture.componentInstance;
    fixture.componentRef.setInput('firma', {
      valida: false, motivo: 'Certificado expirado',
      firmanteNombre: null, firmanteCmp: null,
      firmanteEstablecimiento: null,
      certificadoValidoHasta: null, certificadoSerial: null
    });
    expect(comp.badgeClass()).toBe('firma-invalida');
    expect(comp.badgeIcon()).toBe('pi-exclamation-triangle');
    expect(comp.badgeLabel()).toBe('Firma inválida');
    expect(comp.tooltip()).toContain('expirado');
  });
});
