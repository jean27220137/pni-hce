import { TestBed } from '@angular/core/testing';
import { FirmaInfo } from '../../core/services/historia.service';
import { FirmaBadgeComponent } from './firma-badge.component';

describe('FirmaBadgeComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FirmaBadgeComponent],
    }).compileComponents();
  });

  it('sin firma: clase gris, icono pregunta, label "Sin firma"', () => {
    const fixture = TestBed.createComponent(FirmaBadgeComponent);
    fixture.detectChanges();
    const comp = fixture.componentInstance;
    expect(comp.badgeClass()).toBe('firma-sin-firma');
    expect(comp.badgeIcon()).toBe('pi-question-circle');
    expect(comp.badgeLabel()).toBe('Sin firma');
  });

  it('firma válida: clase verde, icono verified', () => {
    const fixture = TestBed.createComponent(FirmaBadgeComponent);
    fixture.detectChanges();
    const comp = fixture.componentInstance;
    const firmaValida: FirmaInfo = {
      valida: true, motivo: 'OK',
      firmanteNombre: 'Dr. Lopez', firmanteCmp: '12345',
      firmanteEstablecimiento: 'POSTA0001',
      certificadoValidoHasta: '2027-01-01', certificadoSerial: 'SN001'
    };
    fixture.componentRef.setInput('firma', firmaValida);
    fixture.detectChanges();
    expect(comp.badgeClass()).toBe('firma-valida');
    expect(comp.badgeIcon()).toBe('pi-verified');
    expect(comp.badgeLabel()).toContain('Dr. Lopez');
    expect(comp.badgeLabel()).toContain('12345');
  });

  it('firma inválida: clase roja, label "Firma inválida"', () => {
    const fixture = TestBed.createComponent(FirmaBadgeComponent);
    fixture.detectChanges();
    const comp = fixture.componentInstance;
    const firmaInvalida: FirmaInfo = {
      valida: false, motivo: 'Certificado expirado',
      firmanteNombre: null, firmanteCmp: null,
      firmanteEstablecimiento: null,
      certificadoValidoHasta: null, certificadoSerial: null
    };
    fixture.componentRef.setInput('firma', firmaInvalida);
    fixture.detectChanges();
    expect(comp.badgeClass()).toBe('firma-invalida');
    expect(comp.badgeIcon()).toBe('pi-exclamation-triangle');
    expect(comp.badgeLabel()).toBe('Firma inválida');
    expect(comp.tooltip()).toContain('expirado');
  });
});
