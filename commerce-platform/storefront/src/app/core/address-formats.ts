/**
 * What a delivery address looks like in each country the shop delivers to.
 *
 * Mirrors the backend's ShippingAddressRules, which is the authority: these
 * patterns only let the browser say "that is not a French postcode" before the
 * round trip. India is not here — its form is different in kind (a GST state
 * picker, a +91 mobile) rather than in pattern.
 */
export interface AddressFormat {
  /** HTML `pattern` for the postcode, or null when the country has none. */
  readonly postcodePattern: string | null;
  readonly postcodeLabel: string;
  readonly postcodeMax: number;
  /** Whether carriers need the state or province to route the parcel. */
  readonly regionRequired: boolean;
  readonly regionLabel: string;
}

const LOOSE: AddressFormat = {
  postcodePattern: '[A-Za-z0-9 \\-]{2,10}', postcodeLabel: 'Postcode', postcodeMax: 10,
  regionRequired: false, regionLabel: 'State / region',
};

const FORMATS: Readonly<Record<string, AddressFormat>> = {
  US: { postcodePattern: '[0-9]{5}(-[0-9]{4})?', postcodeLabel: 'ZIP code', postcodeMax: 10,
        regionRequired: true, regionLabel: 'State' },
  CA: { postcodePattern: '[A-Za-z][0-9][A-Za-z] ?[0-9][A-Za-z][0-9]', postcodeLabel: 'Postal code',
        postcodeMax: 7, regionRequired: true, regionLabel: 'Province' },
  AU: { postcodePattern: '[0-9]{4}', postcodeLabel: 'Postcode', postcodeMax: 4,
        regionRequired: true, regionLabel: 'State / territory' },
  GB: { postcodePattern: '[A-Za-z]{1,2}[0-9][A-Za-z0-9]? ?[0-9][A-Za-z]{2}', postcodeLabel: 'Postcode',
        postcodeMax: 8, regionRequired: false, regionLabel: 'County' },
  FR: { postcodePattern: '[0-9]{5}', postcodeLabel: 'Code postal', postcodeMax: 5,
        regionRequired: false, regionLabel: 'Région' },
  DE: { postcodePattern: '[0-9]{5}', postcodeLabel: 'Postleitzahl', postcodeMax: 5,
        regionRequired: false, regionLabel: 'Bundesland' },
  SG: { postcodePattern: '[0-9]{6}', postcodeLabel: 'Postal code', postcodeMax: 6,
        regionRequired: false, regionLabel: 'Region' },
  // The UAE has no postcodes; asking for one makes people invent "00000".
  AE: { postcodePattern: null, postcodeLabel: 'Postcode', postcodeMax: 10,
        regionRequired: true, regionLabel: 'Emirate' },
};

export function addressFormatFor(country: string): AddressFormat {
  return FORMATS[country] ?? LOOSE;
}

/** "France" for FR, in English; the code itself if the browser cannot name it. */
export function countryName(code: string): string {
  try {
    return new Intl.DisplayNames(['en'], { type: 'region' }).of(code) ?? code;
  } catch {
    return code;
  }
}
