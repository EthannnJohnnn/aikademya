export function isValidOption(option) {
  return Number.isSafeInteger(option?.id) && option.id > 0
    && typeof option.label === "string" && option.label.trim().length > 0;
}

export function isValidScenario(scenario) {
  return Number.isSafeInteger(scenario?.id) && scenario.id > 0
    && typeof scenario.situation === "string" && scenario.situation.trim().length > 0
    && Array.isArray(scenario.options);
}

export function summarizeScenarios(scenarios) {
  if (!Array.isArray(scenarios)) return { total: 0, attempted: 0, recommended: 0 };
  const interactive = scenarios.filter(item => isValidScenario(item) && item.options.some(isValidOption));
  const attempted = interactive.filter(item => item.attempt && Number.isSafeInteger(item.attempt.selectedOptionId)).length;
  const recommended = interactive.filter(item => item.attempt?.recommended === true).length;
  return { total: interactive.length, attempted, recommended };
}
