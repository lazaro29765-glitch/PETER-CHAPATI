/**
 * AzamPay integration boundary and provider/phone validation.
 *
 * STRICT RULE:
 * Do NOT invent AzamPay endpoints, request schemas, provider strings, or callback signature rules.
 * Supported mobile-money channels initially: MIXX_BY_YAS and MPESA only.
 * Any live gateway operation fails closed with AZAMPAY_DOCS_REQUIRED (HTTP 501) until official
 * AzamPay API documentation has been supplied and wired cleanly here.
 */

export const SUPPORTED_PROVIDERS = new Set(["MIXX_BY_YAS", "MPESA"]);

export class ValidationError extends Error {
  constructor(message, code = "INVALID_REQUEST", status = 400) {
    super(message);
    this.name = "ValidationError";
    this.code = code;
    this.status = status;
  }
}

export class AzamPayNotConfiguredError extends Error {
  constructor(
    message = "AzamPay API integration is awaiting official documentation and credentials.",
    code = "AZAMPAY_DOCS_REQUIRED"
  ) {
    super(message);
    this.name = "AzamPayNotConfiguredError";
    this.code = code;
    this.status = 501;
  }
}

export function normalizeSupportedProvider(rawProvider) {
  const clean = String(rawProvider || "").trim().toUpperCase();
  if (
    clean === "MIXX_BY_YAS" ||
    clean === "MIXX BY YAS" ||
    clean === "LIPA NAMBA MIXX BY YAS" ||
    clean === "TIGO_PESA" ||
    clean === "TIGO" ||
    clean === "MIXX"
  ) {
    return "MIXX_BY_YAS";
  }
  if (clean === "MPESA" || clean === "M-PESA" || clean === "M_PESA" || clean === "VODACOM") {
    return "MPESA";
  }
  throw new ValidationError(
    "Only Mixx by Yas and M-Pesa are currently supported.",
    "UNSUPPORTED_PROVIDER",
    400
  );
}

export function providerDisplayName(canonicalProvider) {
  return canonicalProvider === "MPESA" ? "M-Pesa" : "Mixx by Yas";
}

/**
 * Validates and normalizes Tanzanian mobile phone numbers to canonical 255[67]XXXXXXXX form.
 */
export function normalizeTanzaniaPhone(rawPhone) {
  const digits = String(rawPhone || "").replace(/\D/g, "");
  let canonical = digits;
  if (canonical.startsWith("0") && canonical.length === 10) {
    canonical = "255" + canonical.slice(1);
  }
  if (!/^255[67]\d{8}$/.test(canonical)) {
    throw new ValidationError(
      "Enter a valid Tanzanian mobile money number (e.g., 07XXXXXXXX).",
      "INVALID_PHONE",
      400
    );
  }
  return canonical;
}

/**
 * Unconfigured fail-closed AzamPay adapter.
 * Every gateway operation throws AzamPayNotConfiguredError until verified official specs
 * (auth URL, checkout URL, exact AzamPay provider code mapping, webhook verification, and
 * requery endpoint) are configured.
 */
export function createFailClosedAzamPayGateway() {
  return {
    isConfigured() {
      return false;
    },

    assertConfigured() {
      throw new AzamPayNotConfiguredError();
    },

    async initiateStkPush() {
      throw new AzamPayNotConfiguredError();
    },

    async verifyAndParseCallback() {
      throw new AzamPayNotConfiguredError();
    },

    async requeryTransaction() {
      throw new AzamPayNotConfiguredError();
    },
  };
}
