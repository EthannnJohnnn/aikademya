const POSITIVE_INT_PATTERN = /^[1-9]\d*$/;
const UPLOADED_IMAGE_PATH = /^\/api\/images\/[1-9]\d*$/;
const ALLOWED_UPLOAD_TYPES = new Set(["image/png", "image/jpeg", "image/webp", "image/gif"]);
export const MAX_IMAGE_UPLOAD_BYTES = 2 * 1024 * 1024;

export function parsePositiveInt(value) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value === "number") {
    return Number.isSafeInteger(value) && value > 0
      ? { ok: true, value }
      : { ok: false, value: null };
  }
  const trimmed = String(value).trim();
  if (!trimmed) return { ok: true, value: null };
  if (!POSITIVE_INT_PATTERN.test(trimmed)) return { ok: false, value: null };
  const parsed = Number(trimmed);
  return Number.isSafeInteger(parsed) && parsed > 0
    ? { ok: true, value: parsed }
    : { ok: false, value: null };
}

export function isValidHttpsUrl(value) {
  const trimmed = String(value ?? "").trim();
  if (!trimmed) return true;
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === "https:" && Boolean(parsed.hostname) && !parsed.username && !parsed.password;
  } catch {
    return false;
  }
}

export function isValidLessonImageUrl(value) {
  const trimmed = String(value ?? "").trim();
  if (!trimmed) return true;
  if (UPLOADED_IMAGE_PATH.test(trimmed)) return true;
  return isValidHttpsUrl(trimmed);
}

export function validateImageUploadFile(file) {
  if (!file) return "Choose an image file to upload.";
  if (file.type && !ALLOWED_UPLOAD_TYPES.has(file.type.toLowerCase())) {
    return "Only PNG, JPEG, WebP, and GIF images are supported.";
  }
  if (typeof file.size === "number" && file.size > MAX_IMAGE_UPLOAD_BYTES) {
    return "Image must be 2 MB or smaller.";
  }
  if (typeof file.size === "number" && file.size <= 0) {
    return "The selected image file is empty.";
  }
  return "";
}

export function moveItemInList(items, index, direction) {
  if (!Array.isArray(items)) return null;
  const target = index + direction;
  if (index < 0 || index >= items.length || target < 0 || target >= items.length) {
    return null;
  }
  const copy = [...items];
  const [moved] = copy.splice(index, 1);
  copy.splice(target, 0, moved);
  return copy;
}

export function validateModuleForm({ title = "", description = "" }) {
  const errors = {};
  const cleanTitle = title.trim();
  const cleanDescription = description.trim();

  if (!cleanTitle) {
    errors.title = "Module title is required.";
  } else if (cleanTitle.length > 255) {
    errors.title = "Module title must be 255 characters or fewer.";
  }

  if (cleanDescription.length > 4000) {
    errors.description = "Description must be 4,000 characters or fewer.";
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: {
      title: cleanTitle,
      description: cleanDescription,
    },
  };
}

export function validateLessonForm({
  moduleId,
  title = "",
  contentText = "",
  imageUrl = "",
  imageAlt = "",
  lessonOrder = "",
}) {
  const errors = {};
  const parsedModuleId = parsePositiveInt(moduleId);
  if (!parsedModuleId.ok || parsedModuleId.value === null) {
    errors.moduleId = "Select a valid learning module.";
  }

  const cleanTitle = title.trim();
  if (!cleanTitle) {
    errors.title = "Lesson title is required.";
  } else if (cleanTitle.length > 255) {
    errors.title = "Lesson title must be 255 characters or fewer.";
  }

  const cleanContent = contentText.trim();
  if (cleanContent.length > 16000) {
    errors.contentText = "Lesson content must be 16,000 characters or fewer.";
  }

  const cleanImageUrl = imageUrl.trim();
  if (cleanImageUrl.length > 2048) {
    errors.imageUrl = "Image URL must be 2,048 characters or fewer.";
  } else if (cleanImageUrl && !isValidLessonImageUrl(cleanImageUrl)) {
    errors.imageUrl = "Use an absolute HTTPS image URL without credentials, or upload an image file.";
  }

  const cleanImageAlt = imageAlt.trim();
  if (cleanImageAlt.length > 255) {
    errors.imageAlt = "Image alt text must be 255 characters or fewer.";
  }

  const parsedOrder = parsePositiveInt(lessonOrder);
  if (!parsedOrder.ok) {
    errors.lessonOrder = "Lesson order must be a whole number greater than 0.";
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: {
      moduleId: parsedModuleId.value,
      title: cleanTitle,
      contentText: cleanContent,
      imageUrl: cleanImageUrl,
      imageAlt: cleanImageAlt,
      lessonOrder: parsedOrder.value,
    },
  };
}

export function createOptionDraft(order = 1, recommended = false) {
  return {
    id: `opt-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    label: "",
    feedback: "",
    recommended,
    optionOrder: String(order),
  };
}

export function validateScenarioForm({
  lessonId,
  title = "",
  situation = "",
  prompt = "",
  scenarioOrder = "",
  options = [],
}) {
  const errors = {};
  const parsedLessonId = parsePositiveInt(lessonId);
  if (!parsedLessonId.ok || parsedLessonId.value === null) {
    errors.lessonId = "Select a valid lesson.";
  }

  const cleanTitle = title.trim();
  if (cleanTitle.length > 255) {
    errors.title = "Scenario title must be 255 characters or fewer.";
  }

  const cleanSituation = situation.trim();
  if (!cleanSituation) {
    errors.situation = "Scenario situation is required.";
  } else if (cleanSituation.length > 2000) {
    errors.situation = "Scenario situation must be 2,000 characters or fewer.";
  }

  const cleanPrompt = prompt.trim();
  if (cleanPrompt.length > 1000) {
    errors.prompt = "Decision prompt must be 1,000 characters or fewer.";
  }

  const parsedOrder = parsePositiveInt(scenarioOrder);
  if (!parsedOrder.ok) {
    errors.scenarioOrder = "Scenario order must be a whole number greater than 0.";
  }

  let normalizedOptions = null;
  if (Array.isArray(options) && options.length > 0) {
    const optionErrors = [];
    if (options.length < 2) {
      errors.options = "Interactive scenarios require at least two options (or remove the single option row).";
    }
    let recommendedCount = 0;
    normalizedOptions = options.map((option, index) => {
      const rowError = {};
      const cleanLabel = String(option.label ?? "").trim();
      const cleanFeedback = String(option.feedback ?? "").trim();
      const parsedOptOrder = parsePositiveInt(option.optionOrder);

      if (!cleanLabel) {
        rowError.label = "Option text is required.";
      } else if (cleanLabel.length > 500) {
        rowError.label = "Option text must be 500 characters or fewer.";
      }

      if (!cleanFeedback) {
        rowError.feedback = "Feedback is required.";
      } else if (cleanFeedback.length > 2000) {
        rowError.feedback = "Feedback must be 2,000 characters or fewer.";
      }

      if (!parsedOptOrder.ok) {
        rowError.optionOrder = "Option order must be a whole number greater than 0.";
      }

      if (option.recommended) recommendedCount += 1;
      optionErrors[index] = rowError;

      return {
        label: cleanLabel,
        feedback: cleanFeedback,
        recommended: Boolean(option.recommended),
        optionOrder: parsedOptOrder.value ?? index + 1,
      };
    });

    if (optionErrors.some(item => Object.keys(item).length > 0)) {
      errors.optionRows = optionErrors;
    }
    if (options.length >= 2 && recommendedCount === 0 && !errors.options) {
      errors.options = "Mark at least one option as recommended.";
    }
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: {
      lessonId: parsedLessonId.value,
      title: cleanTitle,
      situation: cleanSituation,
      prompt: cleanPrompt,
      scenarioOrder: parsedOrder.value,
      options: normalizedOptions,
    },
  };
}

export function validateCompetencyForm({ name = "" }) {
  const errors = {};
  const cleanName = name.trim();
  if (!cleanName) {
    errors.name = "Competency name is required.";
  } else if (cleanName.length > 255) {
    errors.name = "Competency name must be 255 characters or fewer.";
  }
  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: { name: cleanName },
  };
}

export function validateMappingForm({ competencyId, moduleId, displayOrder }) {
  const errors = {};
  const parsedCompetencyId = parsePositiveInt(competencyId);
  const parsedModuleId = parsePositiveInt(moduleId);
  const parsedOrder = parsePositiveInt(displayOrder);

  if (!parsedCompetencyId.ok || parsedCompetencyId.value === null) {
    errors.competencyId = "Select a competency.";
  }
  if (!parsedModuleId.ok || parsedModuleId.value === null) {
    errors.moduleId = "Select a module to assign.";
  }
  if (!parsedOrder.ok || parsedOrder.value === null) {
    errors.displayOrder = "Display order must be a whole number greater than 0.";
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: {
      competencyId: parsedCompetencyId.value,
      moduleId: parsedModuleId.value,
      displayOrder: parsedOrder.value,
    },
  };
}

export function createDiagnosticChoiceDraft(points = "") {
  return {
    id: `choice-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    label: "",
    rubricPoints: points === "" ? "" : String(points),
  };
}

export function validateAssessmentForm({ title = "" }) {
  const errors = {};
  const cleanTitle = title.trim();
  if (!cleanTitle) {
    errors.title = "Diagnostic title is required.";
  } else if (cleanTitle.length > 255) {
    errors.title = "Diagnostic title must be 255 characters or fewer.";
  }
  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: { title: cleanTitle },
  };
}

export function validateDiagnosticQuestionForm({
  assessmentId,
  competencyId,
  questionType = "STANDARD",
  prompt = "",
  choices = [],
}) {
  const errors = {};
  const parsedAssessmentId = parsePositiveInt(assessmentId);
  const parsedCompetencyId = parsePositiveInt(competencyId);

  if (!parsedAssessmentId.ok || parsedAssessmentId.value === null) {
    errors.assessmentId = "Select a diagnostic assessment.";
  }
  if (!parsedCompetencyId.ok || parsedCompetencyId.value === null) {
    errors.competencyId = "Select a competency for this question.";
  }

  const normalizedType = questionType === "SCENARIO" ? "SCENARIO" : "STANDARD";
  const cleanPrompt = prompt.trim();
  if (!cleanPrompt) {
    errors.prompt = "Question prompt is required.";
  } else if (cleanPrompt.length > 2000) {
    errors.prompt = "Question prompt must be 2,000 characters or fewer.";
  }

  if (!Array.isArray(choices) || choices.length < 2 || choices.length > 6) {
    errors.choices = "Provide between 2 and 6 answer choices.";
  }

  const choiceRows = [];
  const cleanLabels = [];
  const seenLabels = new Set();
  const parsedPoints = [];
  let hasAnyPoint = false;
  let missingAnyPoint = false;

  (Array.isArray(choices) ? choices : []).forEach((choice, index) => {
    const rowError = {};
    const label = String(choice.label ?? "").trim();
    if (!label) {
      rowError.label = "Choice text is required.";
    } else if (label.length > 300) {
      rowError.label = "Choice text must be 300 characters or fewer.";
    } else {
      const lower = label.toLowerCase();
      if (seenLabels.has(lower)) {
        rowError.label = "Choice labels must be unique.";
      }
      seenLabels.add(lower);
    }
    cleanLabels.push(label);

    if (normalizedType === "STANDARD") {
      const rawPoints = String(choice.rubricPoints ?? "").trim();
      if (rawPoints === "") {
        missingAnyPoint = true;
        parsedPoints.push(null);
      } else {
        hasAnyPoint = true;
        const num = Number(rawPoints);
        if (!Number.isFinite(num) || num < 0) {
          rowError.rubricPoints = "Points must be 0 or greater.";
          parsedPoints.push(null);
        } else {
          parsedPoints.push(num);
        }
      }
    }

    choiceRows[index] = rowError;
  });

  if (normalizedType === "STANDARD" && hasAnyPoint && missingAnyPoint) {
    errors.choices = "Provide rubric points for every choice, or leave all points blank.";
  }
  if (choiceRows.some(row => Object.keys(row).length > 0)) {
    errors.choiceRows = choiceRows;
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    payload: {
      assessmentId: parsedAssessmentId.value,
      competencyId: parsedCompetencyId.value,
      questionType: normalizedType,
      prompt: cleanPrompt,
      choices: cleanLabels,
      choicePoints: normalizedType === "STANDARD" && hasAnyPoint && !missingAnyPoint ? parsedPoints : null,
    },
  };
}
