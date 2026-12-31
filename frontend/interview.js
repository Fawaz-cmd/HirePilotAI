(function () {
  "use strict";

  const API_BASE_URL =
    `${window.location.protocol}//${window.location.hostname}:8081`;
  const QUESTION_LIMIT = 10;
  const MAX_ANSWER_LENGTH = 20000;
  const THEME_STORAGE_KEY = "hirepilot-theme";
  const USER_STORAGE_KEY = "hirepilotUser";
  const RESUME_STATE_KEY = "hirepilotResumeUploadState";
  const ANALYSIS_STATE_KEY = "hirepilotResumeAnalysis";

  const elements = {
    pageNotice: document.getElementById("pageNotice"),
    setupView: document.getElementById("setupView"),
    workspaceView: document.getElementById("workspaceView"),
    completionView: document.getElementById("completionView"),
    reportView: document.getElementById("reportView"),
    resumeSummary: document.getElementById("resumeSummary"),
    setupForm: document.getElementById("interviewSetupForm"),
    targetRole: document.getElementById("targetRole"),
    sessionPreviewText: document.getElementById("sessionPreviewText"),
    startButton: document.getElementById("startInterviewButton"),
    workspaceRole: document.getElementById("workspaceRole"),
    questionNumber: document.getElementById("questionNumber"),
    questionProgressCaption: document.getElementById("questionProgressCaption"),
    questionType: document.getElementById("questionType"),
    questionText: document.getElementById("questionText"),
    answerForm: document.getElementById("answerForm"),
    answerText: document.getElementById("answerText"),
    answerCharCount: document.getElementById("answerCharCount"),
    submitButton: document.getElementById("submitAnswerButton"),
    evaluationLoading: document.getElementById("evaluationLoading"),
    workspaceNotice: document.getElementById("workspaceNotice"),
    evaluationPanel: document.getElementById("evaluationPanel"),
    overallScore: document.getElementById("overallScore"),
    scoreGrid: document.getElementById("scoreGrid"),
    strengthsList: document.getElementById("strengthsList"),
    missingConceptsList: document.getElementById("missingConceptsList"),
    suggestionsList: document.getElementById("suggestionsList"),
    sampleStrongAnswer: document.getElementById("sampleStrongAnswer"),
    continueButton: document.getElementById("continueButton"),
    progressFraction: document.getElementById("progressFraction"),
    progressFill: document.getElementById("progressFill"),
    progressTrack: document.querySelector(".progress-track"),
    questionsCompleted: document.getElementById("questionsCompleted"),
    headingDifficulty: document.getElementById("headingDifficulty"),
    sideDifficulty: document.getElementById("sideDifficulty"),
    completionQuestionCount: document.getElementById("completionQuestionCount"),
    completionAverageScore: document.getElementById("completionAverageScore"),
    completionRole: document.getElementById("completionRole"),
    viewReportButton: document.getElementById("viewReportButton"),
    backToCompletionButton: document.getElementById("backToCompletionButton"),
    reportDescription: document.getElementById("reportDescription"),
    reportContent: document.getElementById("reportContent"),
    themeToggle: document.getElementById("themeToggle")
  };

  const state = {
    user: null,
    resume: null,
    resumeAnalysis: null,
    session: null,
    activeQuestion: null,
    pendingNextQuestion: null,
    evaluations: [],
    retryPayload: null,
    retryAction: null,
    lastEvaluation: null,
    awaitingReview: false,
    questionsCompleted: 0,
    questionStartedAt: Date.now(),
    storageKey: null,
    isSubmitting: false
  };

  class ApiError extends Error {
    constructor(message, status, data, networkFailure) {
      super(message);
      this.name = "ApiError";
      this.status = status || null;
      this.data = data || null;
      this.networkFailure = Boolean(networkFailure);
    }
  }

  async function apiRequest(path, options) {
    let response;
    try {
      response = await fetch(
        API_BASE_URL + path,
        Object.assign({ credentials: "include" }, options || {})
      );
    } catch (error) {
      throw new ApiError(
        "Could not reach the HirePilot server. Check that the backend is running and try again.",
        null,
        null,
        true
      );
    }

    const rawBody = await response.text();
    let data = null;
    if (rawBody.trim()) {
      try {
        data = JSON.parse(rawBody);
      } catch (error) {
        data = { message: rawBody.slice(0, 1000) };
      }
    }

    if (response.status === 401 || response.status === 403) {
      throw new ApiError(
        "Your session may have expired. Sign in again to continue.",
        response.status,
        data
      );
    }

    return {
      ok: response.ok,
      status: response.status,
      data: data || {}
    };
  }

  function setNotice(element, message, options) {
    if (!element) return;
    element.replaceChildren();
    element.hidden = false;
    element.classList.toggle(
      "interview-notice--success",
      Boolean(options && options.success)
    );
    element.classList.toggle(
      "interview-notice--info",
      Boolean(options && options.info)
    );

    const text = document.createElement("span");
    text.textContent = message;
    element.appendChild(text);

    if (options && options.loginLink) {
      const link = document.createElement("a");
      link.href = "login.html";
      link.textContent = " Sign in again.";
      element.appendChild(link);
    }
  }

  function clearNotice(element) {
    if (!element) return;
    element.hidden = true;
    element.replaceChildren();
  }

  function setBusy(button, busy, busyLabel, defaultLabel) {
    if (!button) return;
    button.disabled = Boolean(busy);
    const label = button.querySelector("span");
    if (label) {
      label.textContent = busy ? busyLabel : defaultLabel;
    }
  }

  function readStoredUser() {
    try {
      const user = JSON.parse(sessionStorage.getItem(USER_STORAGE_KEY) || "null");
      return user && user.userId ? user : null;
    } catch (error) {
      console.warn("Could not read the signed-in user.", error);
      return null;
    }
  }

  function applyTheme(theme) {
    const nextTheme = theme === "light" ? "light" : "dark";
    document.documentElement.setAttribute("data-theme", nextTheme);
    if (elements.themeToggle) {
      elements.themeToggle.setAttribute(
        "aria-checked",
        nextTheme === "dark" ? "true" : "false"
      );
      elements.themeToggle.setAttribute(
        "aria-label",
        nextTheme === "dark" ? "Switch to light mode" : "Switch to dark mode"
      );
    }
  }

  function initializeTheme() {
    let savedTheme = "dark";
    try {
      savedTheme = localStorage.getItem(THEME_STORAGE_KEY) || "dark";
    } catch (error) {
      console.warn("Could not read the saved theme.", error);
    }
    applyTheme(savedTheme);

    if (elements.themeToggle) {
      elements.themeToggle.addEventListener("click", function () {
        const nextTheme =
          document.documentElement.getAttribute("data-theme") === "dark"
            ? "light"
            : "dark";
        applyTheme(nextTheme);
        try {
          localStorage.setItem(THEME_STORAGE_KEY, nextTheme);
        } catch (error) {
          console.warn("Could not save the selected theme.", error);
        }
      });
    }
  }

  function setResumeSummaryLoading(message) {
    elements.resumeSummary.classList.remove("resume-summary--ready", "resume-summary--error");
    elements.resumeSummary.replaceChildren();
    const spinner = document.createElement("span");
    spinner.className = "resume-summary__spinner";
    spinner.setAttribute("aria-hidden", "true");
    const label = document.createElement("span");
    label.textContent = message;
    elements.resumeSummary.append(spinner, label);
  }

  function renderResumeSummary(resume) {
    elements.resumeSummary.classList.add("resume-summary--ready");
    elements.resumeSummary.classList.remove("resume-summary--error");
    elements.resumeSummary.replaceChildren();

    const icon = document.createElement("span");
    icon.className = "resume-summary__file";
    icon.setAttribute("aria-hidden", "true");
    icon.innerHTML =
      '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M8 13h8M8 17h6"/></svg>';

    const details = document.createElement("span");
    details.className = "resume-summary__details";
    const filename = document.createElement("strong");
    filename.textContent = resume.originalFilename || "Saved resume";
    const date = document.createElement("small");
    date.textContent = resume.uploadTimestamp
      ? "Uploaded " + new Date(resume.uploadTimestamp).toLocaleDateString()
      : "Latest saved resume";
    const status = document.createElement("span");
    status.className = "resume-summary__status";
    status.textContent = "Personalization ready";
    details.append(filename, date, status);
    elements.resumeSummary.append(icon, details);
  }

  function renderResumeError(message) {
    elements.resumeSummary.classList.add("resume-summary--error");
    elements.resumeSummary.classList.remove("resume-summary--ready");
    elements.resumeSummary.textContent = message;
  }

  function getCachedAnalysis(resumeId) {
    try {
      const cached = JSON.parse(
        sessionStorage.getItem(ANALYSIS_STATE_KEY) || "null"
      );
      if (
        cached &&
        String(cached.resumeId) === String(resumeId) &&
        cached.analysis
      ) {
        return cached.analysis;
      }
    } catch (error) {
      console.warn("Could not read the saved resume analysis.", error);
    }
    return null;
  }

  async function loadLatestResume() {
    setResumeSummaryLoading("Finding your latest resume…");
    setBusy(elements.startButton, true, "Preparing your resume…", "Start interview");
    clearNotice(elements.pageNotice);

    if (!state.user || !state.user.userId) {
      renderResumeError("Sign in to use your saved resume.");
      setNotice(
        elements.pageNotice,
        "Your HirePilot session is missing.",
        { loginLink: true }
      );
      return;
    }

    try {
      const latest = await apiRequest(
        "/api/resumes/user/" +
          encodeURIComponent(state.user.userId) +
          "/latest"
      );

      if (latest.status === 404) {
        renderResumeError("No saved resume was found for this account.");
        setNotice(
          elements.pageNotice,
          "Upload a resume from your dashboard first. Your existing resume will be used here; you will not need to upload it again."
        );
        return;
      }
      if (!latest.ok || !latest.data.resumeId) {
        throw new ApiError(
          latest.data.message || "Could not find your latest resume.",
          latest.status,
          latest.data
        );
      }

      state.resume = latest.data;
      try {
        sessionStorage.setItem(
          RESUME_STATE_KEY,
          JSON.stringify({
            status: latest.data.processingStatus || "UPLOADED",
            fileName: latest.data.originalFilename,
            uploadTimestamp: latest.data.uploadTimestamp,
            processingStatus: latest.data.processingStatus,
            resumeId: latest.data.resumeId
          })
        );
      } catch (error) {
        console.warn("Could not cache latest resume metadata.", error);
      }

      setResumeSummaryLoading("Checking resume analysis…");
      const cachedAnalysis = getCachedAnalysis(latest.data.resumeId);
      if (cachedAnalysis) {
        state.resumeAnalysis = cachedAnalysis;
      } else {
        const analysisResult = await apiRequest(
          "/api/resumes/" +
            encodeURIComponent(latest.data.resumeId) +
            "/analyze"
        );
        if (!analysisResult.ok) {
          throw new ApiError(
            analysisResult.data.message ||
              analysisResult.data.error ||
              "Your resume analysis is not ready yet.",
            analysisResult.status,
            analysisResult.data
          );
        }
        state.resumeAnalysis =
          analysisResult.data.analysis || analysisResult.data;
        if (!state.resumeAnalysis || typeof state.resumeAnalysis !== "object") {
          throw new Error("The resume analysis response was empty.");
        }
        try {
          sessionStorage.setItem(
            ANALYSIS_STATE_KEY,
            JSON.stringify({
              resumeId: latest.data.resumeId,
              analysis: state.resumeAnalysis
            })
          );
        } catch (error) {
          console.warn("Could not cache the resume analysis.", error);
        }
      }

      renderResumeSummary(latest.data);
      setBusy(elements.startButton, false, "Preparing your resume…", "Start interview");
    } catch (error) {
      console.error("Could not load interview resume context.", error);
      renderResumeError("Resume context could not be prepared.");
      const message =
        error instanceof ApiError
          ? error.message
          : error.message || "Could not prepare your saved resume.";
      setNotice(elements.pageNotice, message, {
        loginLink:
          error instanceof ApiError &&
          (error.status === 401 || error.status === 403)
      });
    }
  }

  function getSelectedDifficulty() {
    const selected = document.querySelector(
      'input[name="difficulty"]:checked'
    );
    return selected ? selected.value : "MEDIUM";
  }

  function updateSessionPreview() {
    const role = elements.targetRole.value;
    const difficulty = getSelectedDifficulty();
    elements.sessionPreviewText.replaceChildren();
    elements.sessionPreviewText.append(
      document.createTextNode(role + " ")
    );
    const separator = document.createElement("span");
    separator.textContent = "·";
    elements.sessionPreviewText.append(
      separator,
      document.createTextNode(" " + difficulty.charAt(0) + difficulty.slice(1).toLowerCase())
    );
  }

  function createStorageKey(sessionId) {
    return "hirepilotInterview:" + state.user.userId + ":" + sessionId;
  }

  function saveProgress() {
    if (!state.storageKey) return;
    const snapshot = {
      userId: state.user.userId,
      sessionId: state.session && state.session.sessionId,
      targetRole: state.session && state.session.targetRole,
      resumeId: state.session && state.session.resumeId,
      session: state.session,
      activeQuestion: state.activeQuestion,
      pendingNextQuestion: state.pendingNextQuestion,
      evaluations: state.evaluations,
      retryPayload: state.retryPayload,
      retryAction: state.retryAction,
      lastEvaluation: state.lastEvaluation,
      awaitingReview: state.awaitingReview,
      questionsCompleted: state.questionsCompleted,
      questionStartedAt: state.questionStartedAt,
      answerDraft: state.answerDraft || ""
    };
    try {
      sessionStorage.setItem(state.storageKey, JSON.stringify(snapshot));
    } catch (error) {
      console.warn("Could not save interview progress in this browser.", error);
    }
  }

  function restoreProgress(sessionId) {
    state.storageKey = createStorageKey(sessionId);
    try {
      const saved = JSON.parse(
        sessionStorage.getItem(state.storageKey) || "null"
      );
      if (!saved || String(saved.userId) !== String(state.user.userId)) {
        return;
      }
      state.session = saved.session || null;
      state.activeQuestion = saved.activeQuestion || null;
      state.pendingNextQuestion = saved.pendingNextQuestion || null;
      state.evaluations = Array.isArray(saved.evaluations)
        ? saved.evaluations
        : [];
      state.retryPayload = saved.retryPayload || null;
      state.retryAction = saved.retryAction || null;
      state.lastEvaluation = saved.lastEvaluation || null;
      state.awaitingReview = Boolean(saved.awaitingReview);
      state.questionsCompleted = Number(saved.questionsCompleted) || 0;
      state.questionStartedAt = Number(saved.questionStartedAt) || Date.now();
      state.answerDraft = saved.answerDraft || "";
    } catch (error) {
      console.warn("Could not restore interview progress.", error);
    }
  }

  function updateBrowserSessionUrl(sessionId) {
    const url = new URL(window.location.href);
    url.searchParams.set("sessionId", sessionId);
    window.history.replaceState({}, "", url);
  }

  async function startInterview(event) {
    event.preventDefault();
    if (elements.startButton.disabled || !state.resume || state.isSubmitting) {
      return;
    }

    const userId = Number(state.user && state.user.userId);
    if (!Number.isSafeInteger(userId) || userId <= 0) {
      setNotice(elements.pageNotice, "Your account information is unavailable. Please sign in again.", {
        loginLink: true
      });
      return;
    }

    clearNotice(elements.pageNotice);
    setBusy(elements.startButton, true, "Creating your interview…", "Start interview");
    const payload = {
      userId: userId,
      resumeId: state.resume.resumeId,
      targetRole: elements.targetRole.value,
      difficulty: getSelectedDifficulty()
    };

    try {
      const result = await apiRequest("/api/interviews", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      if (!result.ok) {
        if (result.data.sessionId) {
          setNotice(
            elements.pageNotice,
            (result.data.message || "The first interview question could not be generated.") +
              " A new attempt can be started from this setup screen."
          );
        } else {
          throw new ApiError(
            result.data.message ||
              result.data.error ||
              "Could not create the interview.",
            result.status,
            result.data
          );
        }
        return;
      }
      if (!result.data.sessionId) {
        throw new Error("The interview response did not include a session ID.");
      }

      state.session = result.data;
      state.session.targetRole = payload.targetRole;
      state.session.resumeId = payload.resumeId;
      state.activeQuestion = result.data.currentQuestion || null;
      state.pendingNextQuestion = null;
      state.evaluations = [];
      state.retryPayload = null;
      state.lastEvaluation = null;
      state.awaitingReview = false;
      state.questionsCompleted = 0;
      state.questionStartedAt = Date.now();
      state.storageKey = createStorageKey(result.data.sessionId);
      updateBrowserSessionUrl(result.data.sessionId);
      saveProgress();
      showSession(result.data);
    } catch (error) {
      console.error("Could not start the interview.", error);
      setNotice(
        elements.pageNotice,
        error.message || "Could not create the interview.",
        {
          loginLink:
            error instanceof ApiError &&
            (error.status === 401 || error.status === 403)
        }
      );
    } finally {
      if (!state.session) {
        setBusy(elements.startButton, false, "Creating your interview…", "Start interview");
      }
    }
  }

  async function loadSession(sessionId) {
    const numericSessionId = Number(sessionId);
    if (!Number.isSafeInteger(numericSessionId) || numericSessionId <= 0) {
      setNotice(elements.pageNotice, "That interview session link is not valid.");
      return;
    }
    restoreProgress(numericSessionId);
    setNotice(elements.pageNotice, "Loading your interview session…", { info: true });

    try {
      const result = await apiRequest(
        "/api/interviews/" + encodeURIComponent(numericSessionId)
      );
      if (!result.ok) {
        throw new ApiError(
          result.data.message ||
            result.data.error ||
            "Could not load this interview session.",
          result.status,
          result.data
        );
      }

      state.session = result.data;
      if (!state.storageKey) {
        state.storageKey = createStorageKey(result.data.sessionId);
      }
      if (result.data.status === "COMPLETED") {
        state.questionsCompleted = Math.max(
          state.questionsCompleted,
          state.evaluations.length,
          result.data.currentQuestion
            ? Number(result.data.currentQuestion.questionNumber) || 0
            : 0
        );
        saveProgress();
        showCompletion();
        return;
      }

      if (state.awaitingReview && state.lastEvaluation && state.activeQuestion) {
        showSession(result.data, true);
        renderEvaluation(state.lastEvaluation);
        return;
      }

      state.activeQuestion = result.data.currentQuestion || null;
      state.questionsCompleted = Math.max(
        state.questionsCompleted,
        state.evaluations.length,
        state.activeQuestion
          ? (Number(state.activeQuestion.questionNumber) || 1) - 1
          : 0
      );
      if (!state.activeQuestion) {
        showSessionUnavailable(result.data.status);
        return;
      }
      if (
        state.retryPayload &&
        String(state.retryPayload.questionId) !==
          String(state.activeQuestion.questionId)
      ) {
        state.retryPayload = null;
      }
      showSession(result.data);
    } catch (error) {
      console.error("Could not load the interview session.", error);
      clearNotice(elements.pageNotice);
      elements.setupView.hidden = false;
      setNotice(
        elements.pageNotice,
        error.message || "Could not load this interview session.",
        { loginLink: error instanceof ApiError && error.status === 401 }
      );
    }
  }

  function showSessionUnavailable(status) {
    elements.setupView.hidden = false;
    elements.workspaceView.hidden = true;
    setNotice(
      elements.pageNotice,
      status === "QUESTION_GENERATION_FAILED"
        ? "This session is waiting on its first question. Start a new interview from the setup screen."
        : "This session does not currently have an answerable question. Refresh the session or start a new one."
    );
  }

  function showSession(session, keepActiveQuestion) {
    clearNotice(elements.pageNotice);
    elements.setupView.hidden = true;
    elements.workspaceView.hidden = false;
    elements.completionView.hidden = true;
    elements.reportView.hidden = true;
    state.session = session;
    elements.workspaceRole.textContent =
      session.targetRole || "Personalized for your target role";
    if (!keepActiveQuestion && session.currentQuestion) {
      state.activeQuestion = session.currentQuestion;
    }
    if (!state.activeQuestion) {
      showSessionUnavailable(session.status);
      return;
    }

    elements.workspaceView.hidden = false;
    elements.questionText.textContent =
      state.activeQuestion.questionText || "Question text is unavailable.";
    const number = Number(state.activeQuestion.questionNumber) || 1;
    elements.questionNumber.textContent = String(number).padStart(2, "0");
    elements.questionType.textContent = formatQuestionType(
      state.activeQuestion.questionType
    );
    elements.questionProgressCaption.textContent =
      "Question " + number + " of " + QUESTION_LIMIT;
    const difficulty =
      state.activeQuestion.difficulty || session.difficulty || "MEDIUM";
    elements.headingDifficulty.textContent = difficulty;
    elements.sideDifficulty.textContent = difficulty;
    elements.headingDifficulty.dataset.difficulty = difficulty;
    elements.sideDifficulty.dataset.difficulty = difficulty;

    const isReviewing = state.awaitingReview && Boolean(state.lastEvaluation);
    const restoredRetry =
      state.retryPayload &&
      String(state.retryPayload.questionId) ===
        String(state.activeQuestion.questionId);
    elements.answerForm.hidden = isReviewing;
    elements.answerText.value = restoredRetry
      ? state.retryPayload.answerText
      : state.answerDraft || "";
    updateAnswerCount();
    elements.answerText.disabled = false;
    elements.submitButton.disabled = false;
    setSubmitButtonLabel(
      restoredRetry ? state.retryAction || "evaluation" : null
    );
    elements.evaluationLoading.hidden = true;
    elements.evaluationPanel.hidden = !isReviewing;
    clearNotice(elements.workspaceNotice);
    updateProgress(number);
    if (restoredRetry) {
      setNotice(
        elements.workspaceNotice,
        state.retryAction === "generation"
          ? "Your answer and evaluation were saved. Retry generation to continue; the saved evaluation will be reused."
          : "Your previous answer was saved. Retry with the same question to safely complete its evaluation.",
        { info: true }
      );
    }
    state.questionStartedAt = state.questionStartedAt || Date.now();
    saveProgress();
  }

  function formatQuestionType(value) {
    if (!value) return "INTERVIEW QUESTION";
    return String(value)
      .replace(/_/g, " ")
      .toUpperCase();
  }

  function updateProgress(questionNumber) {
    const completed = Math.min(
      QUESTION_LIMIT,
      Math.max(state.questionsCompleted, state.evaluations.length)
    );
    const progress = (completed / QUESTION_LIMIT) * 100;
    elements.progressFill.style.width = progress + "%";
    elements.progressFraction.textContent =
      completed + " / " + QUESTION_LIMIT;
    elements.questionsCompleted.textContent = String(completed);
    elements.progressTrack.setAttribute("aria-valuenow", String(completed));
    if (completed === 0) {
      elements.questionProgressCaption.textContent =
        "Question " + questionNumber + " of " + QUESTION_LIMIT;
    }
  }

  function updateAnswerCount() {
    const length = elements.answerText.value.length;
    elements.answerCharCount.textContent =
      length.toLocaleString() + " / " + MAX_ANSWER_LENGTH.toLocaleString();
  }

  function setSubmitButtonLabel(retryAction) {
    const label = elements.submitButton.querySelector("span");
    if (label) {
      label.textContent =
        retryAction === "generation"
          ? "Retry generation"
          : retryAction === "evaluation"
            ? "Retry evaluation"
            : "Submit answer";
    }
  }

  function addEvaluationToHistory(question, answer, evaluation) {
    const item = {
      questionId: question.questionId,
      questionNumber: question.questionNumber,
      questionText: question.questionText,
      difficulty: question.difficulty,
      answerText: answer,
      score: evaluation.score,
      technicalCorrectness: evaluation.technicalCorrectness,
      clarity: evaluation.clarity,
      depthOfUnderstanding: evaluation.depthOfUnderstanding,
      relevance: evaluation.relevance,
      strengths: evaluation.strengths,
      missingConcepts: evaluation.missingConcepts,
      improvementSuggestions: evaluation.improvementSuggestions,
      sampleStrongAnswer: evaluation.sampleStrongAnswer
    };
    const existingIndex = state.evaluations.findIndex(
      (entry) => String(entry.questionId) === String(item.questionId)
    );
    if (existingIndex >= 0) {
      state.evaluations[existingIndex] = item;
    } else {
      state.evaluations.push(item);
    }
    state.evaluations.sort(
      (left, right) =>
        (Number(left.questionNumber) || 0) -
        (Number(right.questionNumber) || 0)
    );
  }

  function isRetryableStatus(status) {
    return (
      status === "EVALUATION_FAILED" ||
      status === "EVALUATION_IN_PROGRESS" ||
      status === "NEXT_QUESTION_GENERATION_FAILED" ||
      status === "NEXT_QUESTION_GENERATION_IN_PROGRESS"
    );
  }

  function buildSubmissionPayload(question) {
    const answerText = elements.answerText.value.trim();
    if (!answerText) {
      throw new Error("Write an answer before submitting.");
    }
    if (answerText.length > MAX_ANSWER_LENGTH) {
      throw new Error("Your answer must be 20,000 characters or fewer.");
    }
    const userId = Number(state.user && state.user.userId);
    if (!Number.isSafeInteger(userId) || userId <= 0) {
      throw new Error("Your account information is unavailable. Please sign in again.");
    }

    if (
      state.retryPayload &&
      String(state.retryPayload.questionId) === String(question.questionId)
    ) {
      return state.retryPayload;
    }
    return {
      questionId: question.questionId,
      userId: userId,
      answerText: answerText,
      responseTimeSeconds: Math.max(
        0,
        Math.round((Date.now() - state.questionStartedAt) / 1000)
      )
    };
  }

  async function submitAnswer(event) {
    event.preventDefault();
    if (state.isSubmitting || !state.session || !state.activeQuestion) {
      return;
    }

    let submission;
    try {
      submission = buildSubmissionPayload(state.activeQuestion);
    } catch (error) {
      setNotice(elements.workspaceNotice, error.message);
      return;
    }

    state.isSubmitting = true;
    state.retryPayload = submission;
    state.answerDraft = submission.answerText;
    elements.answerText.disabled = true;
    elements.submitButton.disabled = true;
    elements.evaluationLoading.hidden = false;
    clearNotice(elements.workspaceNotice);
    saveProgress();

    try {
      const result = await apiRequest(
        "/api/interviews/" +
          encodeURIComponent(state.session.sessionId) +
          "/questions/" +
          encodeURIComponent(state.activeQuestion.questionId) +
          "/answers",
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            userId: submission.userId,
            answerText: submission.answerText,
            responseTimeSeconds: submission.responseTimeSeconds
          })
        }
      );

      if (isRetryableStatus(result.data.status)) {
        state.retryPayload = submission;
        state.retryAction = result.data.status.startsWith("NEXT_QUESTION_")
          ? "generation"
          : "evaluation";
        state.answerDraft = submission.answerText;
        elements.answerText.disabled = false;
        elements.submitButton.disabled = false;
        setSubmitButtonLabel(state.retryAction);
        setNotice(
          elements.workspaceNotice,
          result.data.message ||
            "The answer is saved. Retry this same question when you are ready; it will not create a duplicate answer.",
          { info: result.data.status.includes("IN_PROGRESS") }
        );
        saveProgress();
        return;
      }
      if (!result.ok) {
        throw new ApiError(
          result.data.message ||
            result.data.error ||
            "The answer could not be evaluated.",
          result.status,
          result.data
        );
      }
      if (
        typeof result.data.score !== "number" ||
        !Array.isArray(result.data.strengths) ||
        !Array.isArray(result.data.missingConcepts) ||
        !Array.isArray(result.data.improvementSuggestions)
      ) {
        throw new Error("The evaluation response was incomplete. Retry safely to load the saved evaluation.");
      }

      state.retryPayload = null;
      state.retryAction = null;
      state.answerDraft = "";
      state.lastEvaluation = result.data;
      state.awaitingReview = true;
      state.pendingNextQuestion = result.data.nextQuestion || null;
      state.questionsCompleted = Math.max(
        state.questionsCompleted,
        Number(state.activeQuestion.questionNumber) || 0
      );
      updateProgress(Number(state.activeQuestion.questionNumber) || 1);
      addEvaluationToHistory(
        state.activeQuestion,
        submission.answerText,
        result.data
      );
      elements.answerForm.hidden = true;
      elements.answerText.disabled = false;
      renderEvaluation(result.data);

      if (!state.pendingNextQuestion) {
        try {
          const latestSession = await fetchSessionState();
          state.session = latestSession;
          if (latestSession.status === "COMPLETED") {
            elements.continueButton.querySelector("span").textContent =
              "View completion";
          } else {
            elements.continueButton.querySelector("span").textContent =
              "Continue";
          }
        } catch (error) {
          setNotice(
            elements.workspaceNotice,
            "Your evaluation is saved. We could not confirm the next session state; continue will safely check it again.",
            { info: true }
          );
        }
      } else {
        state.session.currentQuestion = state.pendingNextQuestion;
        state.session.difficulty =
          state.pendingNextQuestion.difficulty || state.session.difficulty;
        elements.continueButton.querySelector("span").textContent =
          "Continue to next question";
      }

      saveProgress();
    } catch (error) {
      console.error("Answer submission did not complete.", error);
      state.retryPayload = submission;
      state.retryAction = state.retryAction || "evaluation";
      state.answerDraft = submission.answerText;
      elements.answerText.disabled = false;
      elements.submitButton.disabled = false;
      setSubmitButtonLabel(state.retryAction);
      setNotice(
        elements.workspaceNotice,
        error.message ||
          "We could not confirm the evaluation. Retry safely with the same answer.",
        {
          loginLink:
            error instanceof ApiError &&
            (error.status === 401 || error.status === 403)
        }
      );
      saveProgress();
    } finally {
      state.isSubmitting = false;
      elements.evaluationLoading.hidden = true;
      if (!elements.answerForm.hidden && !state.retryPayload) {
        elements.submitButton.disabled = false;
        elements.answerText.disabled = false;
      }
    }
  }

  async function fetchSessionState() {
    const result = await apiRequest(
      "/api/interviews/" + encodeURIComponent(state.session.sessionId)
    );
    if (!result.ok) {
      throw new ApiError(
        result.data.message ||
          result.data.error ||
          "Could not refresh the interview session.",
        result.status,
        result.data
      );
    }
    return result.data;
  }

  function renderEvaluation(evaluation) {
    elements.evaluationPanel.hidden = false;
    elements.evaluationLoading.hidden = true;
    elements.overallScore.textContent = formatScore(evaluation.score);
    elements.scoreGrid.replaceChildren();

    [
      ["Technical correctness", evaluation.technicalCorrectness],
      ["Clarity", evaluation.clarity],
      ["Depth of understanding", evaluation.depthOfUnderstanding],
      ["Relevance", evaluation.relevance]
    ].forEach(function (item) {
      const wrapper = document.createElement("div");
      wrapper.className = "score-item";
      const heading = document.createElement("div");
      heading.className = "score-item__heading";
      const label = document.createElement("span");
      label.textContent = item[0];
      const value = document.createElement("strong");
      value.textContent = formatScore(item[1]) + "/10";
      heading.append(label, value);

      const track = document.createElement("div");
      track.className = "score-item__track";
      const fill = document.createElement("span");
      const score = Math.max(0, Math.min(10, Number(item[1]) || 0));
      fill.style.width = (score * 10) + "%";
      track.appendChild(fill);
      wrapper.append(heading, track);
      elements.scoreGrid.appendChild(wrapper);
    });

    renderStringList(elements.strengthsList, evaluation.strengths, "No specific strengths were listed.");
    renderStringList(
      elements.missingConceptsList,
      evaluation.missingConcepts,
      "No additional concepts were flagged."
    );
    renderStringList(
      elements.suggestionsList,
      evaluation.improvementSuggestions,
      "No additional suggestions were provided."
    );
    elements.sampleStrongAnswer.textContent =
      evaluation.sampleStrongAnswer || "A sample answer was not included.";
  }

  function formatScore(value) {
    const score = Number(value);
    return Number.isFinite(score) ? score.toFixed(1).replace(/\.0$/, "") : "—";
  }

  function renderStringList(list, values, emptyMessage) {
    list.replaceChildren();
    const entries = Array.isArray(values)
      ? values.filter(
          (value) => typeof value === "string" && value.trim().length > 0
        )
      : [];
    if (entries.length === 0) {
      const empty = document.createElement("li");
      empty.className = "feedback-empty";
      empty.textContent = emptyMessage;
      list.appendChild(empty);
      return;
    }
    entries.forEach(function (entry) {
      const item = document.createElement("li");
      item.textContent = entry;
      list.appendChild(item);
    });
  }

  async function continueInterview() {
    if (!state.awaitingReview || state.isSubmitting) return;

    if (
      state.session &&
      state.session.status === "COMPLETED" &&
      !state.pendingNextQuestion
    ) {
      showCompletion();
      return;
    }

    let nextQuestion = state.pendingNextQuestion;
    if (!nextQuestion) {
      elements.continueButton.disabled = true;
      elements.continueButton.querySelector("span").textContent =
        "Checking session…";
      try {
        const latestSession = await fetchSessionState();
        state.session = latestSession;
        if (latestSession.status === "COMPLETED") {
          state.questionsCompleted = Math.max(
            state.questionsCompleted,
            state.evaluations.length
          );
          saveProgress();
          showCompletion();
          return;
        }
        nextQuestion = latestSession.currentQuestion || null;
        if (
          !nextQuestion ||
          String(nextQuestion.questionId) ===
            String(state.activeQuestion.questionId)
        ) {
          throw new Error(
            "The next question is not ready yet. Try continuing again shortly."
          );
        }
      } catch (error) {
        setNotice(elements.workspaceNotice, error.message || "Could not refresh the interview.");
        return;
      } finally {
        elements.continueButton.disabled = false;
        elements.continueButton.querySelector("span").textContent =
          state.session && state.session.status === "COMPLETED"
            ? "View completion"
            : "Continue";
      }
    }

    if (!nextQuestion) return;
    state.activeQuestion = nextQuestion;
    state.pendingNextQuestion = null;
    state.lastEvaluation = null;
    state.awaitingReview = false;
    state.retryPayload = null;
    state.retryAction = null;
    state.answerDraft = "";
    state.questionStartedAt = Date.now();
    if (state.session) {
      state.session.currentQuestion = nextQuestion;
      state.session.difficulty =
        nextQuestion.difficulty || state.session.difficulty;
      state.session.status = "ACTIVE";
    }
    elements.evaluationPanel.hidden = true;
    elements.answerForm.hidden = false;
    elements.answerText.value = "";
    state.answerDraft = "";
    elements.answerText.disabled = false;
    elements.submitButton.disabled = false;
    setSubmitButtonLabel(null);
    clearNotice(elements.workspaceNotice);
    showSession(state.session, true);
    saveProgress();
    elements.questionText.scrollIntoView({ behavior: "smooth", block: "center" });
  }

  function showCompletion() {
    elements.setupView.hidden = true;
    elements.workspaceView.hidden = true;
    elements.reportView.hidden = true;
    elements.completionView.hidden = false;
    clearNotice(elements.pageNotice);
    const role =
      (state.session && state.session.targetRole) ||
      (elements.targetRole && elements.targetRole.value) ||
      "Technical role";
    elements.completionRole.textContent = role;
    const average = state.evaluations.length
      ? state.evaluations.reduce(
          (sum, entry) => sum + (Number(entry.score) || 0),
          0
        ) / state.evaluations.length
      : null;
    elements.completionAverageScore.textContent =
      average === null ? "—" : formatScore(average) + "/10";
    elements.completionQuestionCount.textContent = String(
      Math.max(state.evaluations.length, state.questionsCompleted)
    );
    saveProgress();
  }

  function showReport() {
    elements.completionView.hidden = true;
    elements.reportView.hidden = false;
    elements.reportDescription.textContent =
      (state.session && state.session.targetRole
        ? state.session.targetRole + " · "
        : "") +
      "Completed interview feedback from this browser session.";
    elements.reportContent.replaceChildren();
    if (state.evaluations.length === 0) {
      const empty = document.createElement("p");
      empty.className = "report-empty";
      empty.textContent =
        "The interview is complete. Detailed answer history is not available in this browser session; the current session API provides completion status and the current question, but does not expose a full report endpoint.";
      elements.reportContent.appendChild(empty);
      return;
    }

    state.evaluations.forEach(function (entry) {
      const card = document.createElement("article");
      card.className = "report-entry";
      const heading = document.createElement("div");
      heading.className = "report-entry__heading";
      const title = document.createElement("h2");
      title.textContent =
        "Question " + (entry.questionNumber || "—");
      const score = document.createElement("span");
      score.className = "report-entry__score";
      score.textContent = formatScore(entry.score) + " / 10";
      heading.append(title, score);

      const question = document.createElement("p");
      question.textContent = entry.questionText || "Question text unavailable.";
      const meta = document.createElement("p");
      meta.className = "report-entry__meta";
      meta.textContent =
        (entry.difficulty || "Difficulty unavailable") +
        " · Technical " +
        formatScore(entry.technicalCorrectness) +
        " · Clarity " +
        formatScore(entry.clarity);
      card.append(heading, question, meta);

      if (entry.strengths && entry.strengths.length) {
        const strengths = document.createElement("p");
        strengths.className = "report-entry__meta";
        strengths.textContent = "Strengths: " + entry.strengths.join(" · ");
        card.appendChild(strengths);
      }
      elements.reportContent.appendChild(card);
    });
  }

  function initialize() {
    initializeTheme();
    state.user = readStoredUser();
    if (elements.startButton) {
      elements.startButton.disabled = true;
    }
    elements.targetRole.addEventListener("change", updateSessionPreview);
    document
      .querySelectorAll('input[name="difficulty"]')
      .forEach((input) => input.addEventListener("change", updateSessionPreview));
    elements.setupForm.addEventListener("submit", startInterview);
    elements.answerForm.addEventListener("submit", submitAnswer);
    elements.answerText.addEventListener("input", function () {
      updateAnswerCount();
      state.answerDraft = elements.answerText.value;
      saveProgress();
    });
    elements.continueButton.addEventListener("click", continueInterview);
    elements.viewReportButton.addEventListener("click", showReport);
    elements.backToCompletionButton.addEventListener("click", function () {
      elements.reportView.hidden = true;
      elements.completionView.hidden = false;
    });
    updateSessionPreview();

    const sessionId = new URLSearchParams(window.location.search).get("sessionId");
    if (sessionId && state.user) {
      loadSession(sessionId);
      return;
    }
    loadLatestResume();
  }

  initialize();
})();
