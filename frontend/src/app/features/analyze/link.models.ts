/** Mirror of the API record br.dev.erick.scamradar.link.dto.LinkXray. */

/** FOUND: the registry answered; NOT_FOUND: it does not know the domain; UNKNOWN: it could not be asked; OFF: not asked. */
export type DomainAgeStatus = 'FOUND' | 'NOT_FOUND' | 'UNKNOWN' | 'OFF';

export interface LinkXray {
  url: string;
  host: string;
  /** The part of the address someone registered: "conta-segura.app" in "nubank.conta-segura.app". */
  domain: string | null;
  officialBrand: string | null;
  imitatedBrand: string | null;
  imitatedDomain: string | null;
  registeredOn: string | null;
  ageDays: number | null;
  ageStatus: DomainAgeStatus;
  flags: string[];
  /** Read from a QR code, so nobody could see the address; absent in analyses made before QR codes were read. */
  fromQrCode?: boolean;
}
