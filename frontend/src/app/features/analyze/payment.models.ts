/** Mirrors of the API records in br.dev.erick.scamradar.payment.dto. */

export type SegmentRole =
  | 'BANK'
  | 'CURRENCY'
  | 'FREE_FIELD'
  | 'CHECK_DIGIT'
  | 'GENERAL_CHECK_DIGIT'
  | 'DUE_FACTOR'
  | 'AMOUNT'
  | 'PRODUCT'
  | 'SEGMENT'
  | 'VALUE_KIND';

export interface Segment {
  label: string;
  start: number;
  end: number;
  role: SegmentRole;
}

export interface DigitCheck {
  label: string;
  start: number;
  end: number;
  expected: number;
  found: number;
  ok: boolean;
}

export interface BoletoXray {
  slipKind: 'BANK_SLIP' | 'UTILITY';
  source: 'LINE' | 'BARCODE';
  line: string;
  barcode: string;
  segments: Segment[];
  bankCode: string | null;
  bankName: string | null;
  utilitySegment: string | null;
  valueKind: string | null;
  amount: number | null;
  dueDate: string | null;
  overdue: boolean;
  checks: DigitCheck[];
  valid: boolean;
  /** The bars read from the picture or PDF say the same as the written line; absent in older analyses. */
  barsConfirmed?: boolean;
}

export interface PixXray {
  crcValid: boolean;
  crc: string | null;
  expectedCrc: string;
  receiverName: string | null;
  receiverCity: string | null;
  amount: number | null;
  key: string | null;
  keyType: 'CPF' | 'CNPJ' | 'PHONE' | 'EMAIL' | 'RANDOM' | null;
  keyLabel: string | null;
  personalKey: boolean;
  txid: string | null;
  description: string | null;
  dynamic: boolean;
  dynamicHost: string | null;
  singleUse: boolean;
  problems: string[];
}
