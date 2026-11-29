export function answeredCount(answers) {
  return Object.values(answers).filter((choiceId) => choiceId != null).length;
}

export function isComplete(questions, answers) {
  return questions.length > 0 && questions.every((question) => answers[question.questionId] != null);
}

export function progressPercent(questions, answers) {
  return questions.length ? Math.round((answeredCount(answers) / questions.length) * 100) : 0;
}

export function responsePayload(questions, answers) {
  return questions.map(({ questionId }) => ({ questionId, choiceId: answers[questionId] }));
}
