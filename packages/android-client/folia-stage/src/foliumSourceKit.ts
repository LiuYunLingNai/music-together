export const errorMessage = (thrown: unknown): string => {
  if (thrown instanceof Error) {
    if (thrown.message) return thrown.message;
    const { errors, cause } = thrown as { errors?: unknown; cause?: unknown };
    const inside = Array.isArray(errors) ? errors[0] : cause;
    return inside instanceof Error ? inside.message : "";
  }
  if (typeof thrown !== "object" || thrown === null) return String(thrown);
  try {
    return JSON.stringify(thrown) ?? Object.prototype.toString.call(thrown);
  } catch {
    return Object.prototype.toString.call(thrown);
  }
};

export const codeText = (value: unknown): string | undefined =>
  typeof value === "string"
    ? value
    : typeof value === "number" && Number.isFinite(value)
      ? String(value)
      : undefined;

export const errorFields = (thrown: unknown) => {
  const { name, code, stack } = (thrown instanceof Error ? thrown : {}) as {
    name?: unknown;
    code?: unknown;
    stack?: unknown;
  };
  const held = codeText(code);
  return {
    name: typeof name === "string" && name ? name : "Error",
    message: errorMessage(thrown),
    ...(held !== undefined ? { code: held } : {}),
    ...(typeof stack === "string" && stack ? { stack } : {}),
  };
};

export const isLoginRequestTimeout = (error: unknown): boolean =>
  error instanceof Error && error.name === "LoginRequestTimeout";

export const PERSONAL_FM_MODE_INFO = Object.freeze([
  Object.freeze({ id: "DEFAULT", labelFallback: "Default", keywords: Object.freeze(["moren", "mr"]) }),
  Object.freeze({ id: "FAMILIAR", labelFallback: "Familiar", keywords: Object.freeze(["shuxi", "sx"]) }),
  Object.freeze({ id: "EXPLORE", labelFallback: "Explore", keywords: Object.freeze(["tansuo", "ts"]) }),
  Object.freeze({ id: "PUZZLE_MODE_RCMD", labelFallback: "Puzzle", keywords: Object.freeze(["pintu", "pt"]) }),
  Object.freeze({ id: "SCENE_RCMD", labelFallback: "Scene", keywords: Object.freeze(["changjing", "cj"]) }),
]);
