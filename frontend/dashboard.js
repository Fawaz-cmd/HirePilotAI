/* =============================================
   HirePilot AI — Dashboard JavaScript
   Self-contained dashboard controller
   ============================================= */

(function () {
    'use strict';

    /* =========================================
       LOGGED-IN USER
       ========================================= */

    var userNameEl = document.getElementById('sidebarUserName');
    var heroUserNameEl = document.getElementById('heroUserName');
    var headerAvatar = document.getElementById('headerAvatar');

    var currentUser = null;

    try {
        var storedUser = sessionStorage.getItem('hirepilotUser');

        if (storedUser) {
            currentUser = JSON.parse(storedUser);

            var fullName = currentUser.fullName || 'User';
            var firstName = fullName.trim().split(/\s+/)[0];

            if (userNameEl) {
                userNameEl.textContent = fullName;
            }

            if (heroUserNameEl) {
                heroUserNameEl.textContent = firstName + '.';
            }

            if (headerAvatar) {
                headerAvatar.textContent =
                    firstName.charAt(0).toUpperCase();

                headerAvatar.setAttribute(
                    'title',
                    fullName
                );
            }
        }

    } catch (error) {
        console.error(
            'Could not load logged-in user.',
            error
        );
    }


    /* =========================================
       THEME TOGGLE
       ========================================= */

    var STORAGE_KEY = 'hirepilot-theme';
    var themeToggle = document.getElementById('themeToggle');
    var root = document.documentElement;

    function applyTheme(theme) {

        var nextTheme =
            theme === 'light'
                ? 'light'
                : 'dark';

        root.setAttribute(
            'data-theme',
            nextTheme
        );

        if (themeToggle) {

            themeToggle.setAttribute(
                'aria-checked',
                nextTheme === 'light'
                    ? 'false'
                    : 'true'
            );

            themeToggle.setAttribute(
                'aria-label',
                nextTheme === 'light'
                    ? 'Switch to dark mode'
                    : 'Switch to light mode'
            );
        }
    }

    function initTheme() {

        var savedTheme = null;

        try {
            savedTheme =
                localStorage.getItem(
                    STORAGE_KEY
                );

        } catch (error) {
            console.warn(
                'Could not read saved theme.'
            );
        }

        applyTheme(
            savedTheme || 'dark'
        );
    }

    if (themeToggle) {

        themeToggle.addEventListener(
            'click',
            function () {

                var currentTheme =
                    root.getAttribute(
                        'data-theme'
                    ) || 'dark';

                var nextTheme =
                    currentTheme === 'dark'
                        ? 'light'
                        : 'dark';

                applyTheme(nextTheme);

                try {

                    localStorage.setItem(
                        STORAGE_KEY,
                        nextTheme
                    );

                } catch (error) {

                    console.warn(
                        'Could not save theme.'
                    );
                }
            }
        );
    }

    initTheme();


    /* =========================================
       SIDEBAR — MOBILE
       ========================================= */

    var sidebar =
        document.getElementById('sidebar');

    var sidebarOverlay =
        document.getElementById(
            'sidebarOverlay'
        );

    var menuToggle =
        document.getElementById(
            'menuToggle'
        );

    function openSidebar() {

        if (!sidebar) return;

        sidebar.classList.add(
            'is-open'
        );

        if (sidebarOverlay) {
            sidebarOverlay.classList.add(
                'is-active'
            );
        }
    }

    function closeSidebar() {

        if (!sidebar) return;

        sidebar.classList.remove(
            'is-open'
        );

        if (sidebarOverlay) {
            sidebarOverlay.classList.remove(
                'is-active'
            );
        }
    }

    if (menuToggle) {

        menuToggle.addEventListener(
            'click',
            function () {

                if (
                    sidebar &&
                    sidebar.classList.contains(
                        'is-open'
                    )
                ) {
                    closeSidebar();
                } else {
                    openSidebar();
                }
            }
        );
    }

    if (sidebarOverlay) {

        sidebarOverlay.addEventListener(
            'click',
            closeSidebar
        );
    }


    /* =========================================
       NAVIGATION
       ========================================= */

    var navItems =
        document.querySelectorAll(
            '.nav-item'
        );

    navItems.forEach(
        function (item) {

            item.addEventListener(
                'click',
                function (e) {

                    var href =
                        item.getAttribute(
                            'href'
                        );

                    if (
                        href &&
                        href.startsWith('#') &&
                        href.length > 1
                    ) {

                        var target =
                            document.querySelector(
                                href
                            );

                        if (target) {

                            e.preventDefault();

                            target.scrollIntoView({
                                behavior: 'smooth',
                                block: 'start'
                            });
                        }
                    }

                    navItems.forEach(
                        function (navItem) {
                            navItem.classList.remove(
                                'nav-item--active'
                            );
                        }
                    );

                    item.classList.add(
                        'nav-item--active'
                    );

                    if (
                        window.innerWidth <= 640
                    ) {
                        closeSidebar();
                    }
                }
            );
        }
    );


    /* =========================================
       RESUME UPLOAD
       ========================================= */

    var uploadZone =
        document.getElementById(
            'uploadZone'
        );

    var resumeFileInput =
        document.getElementById(
            'resumeFileInput'
        );

    var uploadResumeButton =
        document.getElementById(
            'uploadResumeButton'
        );

    var uploadTitle =
        uploadZone
            ? uploadZone.querySelector(
                '.upload-zone__title'
            )
            : null;

    var uploadHint =
        uploadZone
            ? uploadZone.querySelector(
                '.upload-zone__hint'
            )
            : null;

    var MAX_FILE_SIZE =
        5 * 1024 * 1024;

    var ALLOWED_EXTENSIONS = [
        '.pdf',
        '.docx'
    ];

    var RESUME_STATE_KEY =
        'hirepilotResumeUploadState';


    /* -----------------------------------------
       FORMAT FILE SIZE
       ----------------------------------------- */

    function formatFileSize(bytes) {

        if (bytes < 1024) {
            return bytes + ' B';
        }

        if (bytes < 1024 * 1024) {
            return (
                (bytes / 1024).toFixed(1) +
                ' KB'
            );
        }

        return (
            (bytes / (1024 * 1024)).toFixed(1) +
            ' MB'
        );
    }


    /* -----------------------------------------
       UPDATE UPLOAD UI
       ----------------------------------------- */

    function setUploadState(
        title,
        hint,
        state
    ) {

        if (uploadTitle) {

            uploadTitle.textContent =
                title;

            if (state === 'error') {

                uploadTitle.style.color =
                    '#ff6b7a';

            } else {

                uploadTitle.style.color =
                    '';
            }
        }

        if (uploadHint) {
            uploadHint.textContent =
                hint;
        }

        if (uploadZone) {

            uploadZone.setAttribute(
                'data-upload-state',
                state || ''
            );
        }
    }


    /* -----------------------------------------
       RESTORE SUCCESS STATE
       ----------------------------------------- */

    function restoreResumeState() {

        try {

            var savedState =
                sessionStorage.getItem(
                    RESUME_STATE_KEY
                );

            if (!savedState) {
                return;
            }

            var state =
                JSON.parse(savedState);

            if (
                state &&
                state.status === 'UPLOADED'
            ) {

                setUploadState(
                    'Resume uploaded successfully!',
                    state.fileName +
                    ' · Ready for analysis',
                    'success'
                );

                if (uploadResumeButton) {

                    uploadResumeButton.disabled =
                        false;

                    uploadResumeButton.textContent =
                        'Replace Resume';
                }
            }

        } catch (error) {

            console.warn(
                'Could not restore resume state.',
                error
            );
        }
    }


    /* -----------------------------------------
       UPLOAD RESUME
       ----------------------------------------- */

    async function uploadResume(file) {

        if (!file) {
            return;
        }


        /* ---------- FILE TYPE ---------- */

        var lowerName =
            file.name.toLowerCase();

        var lastDot =
            lowerName.lastIndexOf('.');

        var extension =
            lastDot >= 0
                ? lowerName.substring(lastDot)
                : '';

        if (
            !ALLOWED_EXTENSIONS.includes(
                extension
            )
        ) {

            setUploadState(
                'Invalid file type',
                'Only PDF or DOCX files are allowed.',
                'error'
            );

            return;
        }


        /* ---------- FILE SIZE ---------- */

        if (file.size > MAX_FILE_SIZE) {

            setUploadState(
                'File is too large',
                'Maximum allowed size is 5 MB.',
                'error'
            );

            return;
        }


        /* ---------- USER SESSION ---------- */

        var storedUser =
            sessionStorage.getItem(
                'hirepilotUser'
            );

        if (!storedUser) {

            setUploadState(
                'Session expired',
                'Please log in again.',
                'error'
            );

            return;
        }

        var user;

        try {

            user =
                JSON.parse(
                    storedUser
                );

        } catch (error) {

            console.error(
                'Could not parse logged-in user.',
                error
            );

            setUploadState(
                'Account error',
                'Please log in again.',
                'error'
            );

            return;
        }

        if (!user.userId) {

            setUploadState(
                'Account information missing',
                'Please log in again.',
                'error'
            );

            return;
        }


        /* ---------- FORM DATA ---------- */

        var formData =
            new FormData();

        formData.append(
            'file',
            file
        );

        formData.append(
            'userId',
            user.userId
        );


        /* ---------- UPLOADING ---------- */

        setUploadState(
            'Uploading resume...',
            'Please wait a moment.',
            'uploading'
        );

        if (uploadResumeButton) {

            uploadResumeButton.disabled =
                true;

            uploadResumeButton.textContent =
                'Uploading...';
        }


        try {

            var response =
                await fetch(
                    `${window.location.protocol}//${window.location.hostname}:8081/api/resumes/upload`,
                    {
                        method: 'POST',
                        credentials: 'include',
                        body: formData
                    }
                );


            var result =
                await response.json();


            /* ---------- SERVER ERROR ---------- */

            if (!response.ok) {

                throw new Error(
                    result.error ||
                    result.message ||
                    'Resume upload failed.'
                );
            }


            /* ---------- SUCCESS ---------- */

            setUploadState(
                'Resume uploaded successfully!',
                file.name +
                ' · ' +
                formatFileSize(file.size) +
                ' · Ready for analysis',
                'success'
            );


            if (uploadResumeButton) {

                uploadResumeButton.disabled =
                    false;

                uploadResumeButton.textContent =
                    'Replace Resume';
            }


            /* ---------- SAVE SUCCESS STATE ---------- */

            try {

                sessionStorage.setItem(
                    RESUME_STATE_KEY,
                    JSON.stringify({
                        status: 'UPLOADED',
                        fileName: file.name,
                        fileSize: file.size,
                        resumeId: result.id
                    })
                );

            } catch (error) {

                console.warn(
                    'Could not save resume state.',
                    error
                );
            }


        } catch (error) {

            console.error(
                'Resume upload error:',
                error
            );


            setUploadState(
                'Upload failed',
                error.message ||
                'Unable to upload your resume.',
                'error'
            );


            if (uploadResumeButton) {

                uploadResumeButton.disabled =
                    false;

                uploadResumeButton.textContent =
                    'Try Again';
            }

        } finally {

            if (resumeFileInput) {
                resumeFileInput.value = '';
            }
        }
    }


    /* -----------------------------------------
       FILE PICKER
       ----------------------------------------- */

    if (
        uploadResumeButton &&
        resumeFileInput
    ) {

        uploadResumeButton.addEventListener(
            'click',
            function (e) {

                e.preventDefault();
                e.stopPropagation();

                resumeFileInput.click();
            }
        );
    }


    /* -----------------------------------------
       UPLOAD ZONE CLICK
       ----------------------------------------- */

    if (
        uploadZone &&
        resumeFileInput
    ) {

        uploadZone.addEventListener(
            'click',
            function (e) {

                if (
                    e.target.closest &&
                    e.target.closest(
                        '#uploadResumeButton'
                    )
                ) {
                    return;
                }

                resumeFileInput.click();
            }
        );
    }


    /* -----------------------------------------
       FILE SELECTED
       ----------------------------------------- */

    if (resumeFileInput) {

        resumeFileInput.addEventListener(
            'change',
            function () {

                var file =
                    resumeFileInput.files[0];

                if (file) {
                    uploadResume(file);
                }
            }
        );
    }


    /* -----------------------------------------
       DRAG & DROP
       ----------------------------------------- */

    if (uploadZone) {

        uploadZone.addEventListener(
            'dragenter',
            function (e) {

                e.preventDefault();
                e.stopPropagation();

                uploadZone.classList.add(
                    'dragover'
                );
            }
        );

        uploadZone.addEventListener(
            'dragover',
            function (e) {

                e.preventDefault();
                e.stopPropagation();

                uploadZone.classList.add(
                    'dragover'
                );
            }
        );

        uploadZone.addEventListener(
            'dragleave',
            function (e) {

                e.preventDefault();
                e.stopPropagation();

                uploadZone.classList.remove(
                    'dragover'
                );
            }
        );

        uploadZone.addEventListener(
            'drop',
            function (e) {

                e.preventDefault();
                e.stopPropagation();

                uploadZone.classList.remove(
                    'dragover'
                );

                var files =
                    e.dataTransfer.files;

                if (
                    files &&
                    files.length > 0
                ) {

                    uploadResume(
                        files[0]
                    );
                }
            }
        );
    }


    /* -----------------------------------------
       KEYBOARD ACCESSIBILITY
       ----------------------------------------- */

    if (
        uploadZone &&
        resumeFileInput
    ) {

        uploadZone.addEventListener(
            'keydown',
            function (e) {

                if (
                    e.key === 'Enter' ||
                    e.key === ' '
                ) {

                    e.preventDefault();

                    resumeFileInput.click();
                }
            }
        );
    }


    /* -----------------------------------------
       RESTORE PREVIOUS UPLOAD STATE
       ----------------------------------------- */

    restoreResumeState();


    /* =========================================
       RING ANIMATIONS
       ========================================= */

    var READINESS_RADIUS = 92;
    var READINESS_CIRCUMFERENCE =
        2 * Math.PI * READINESS_RADIUS;
    function animateRing(
        fillEl,
        valueEl,
        circumference,
        targetPercent,
        duration
    ) {

        if (!fillEl) {
            return;
        }

        var offset =
            circumference -
            (
                circumference *
                targetPercent /
                100
            );

        fillEl.style.strokeDashoffset =
            circumference;

        void fillEl.getBoundingClientRect();

        fillEl.style.transition =
            'stroke-dashoffset ' +
            duration +
            'ms cubic-bezier(0.25, 0.46, 0.45, 0.94)';

        fillEl.style.strokeDashoffset =
            offset;


        if (!valueEl) {
            return;
        }

        var startTime = null;

        function step(timestamp) {

            if (!startTime) {
                startTime = timestamp;
            }

            var progress =
                Math.min(
                    (
                        timestamp -
                        startTime
                    ) / duration,
                    1
                );

            var eased =
                1 -
                Math.pow(
                    1 - progress,
                    3
                );

            valueEl.textContent =
                Math.round(
                    eased *
                    targetPercent
                ) + '%';

            if (progress < 1) {
                requestAnimationFrame(
                    step
                );
            }
        }

        requestAnimationFrame(step);
    }


    function initRings() {

        setTimeout(
            function () {

                var readinessFill =
                    document.getElementById(
                        'readinessFill'
                    );

                if (
                    !readinessFill ||
                    readinessFill.dataset.analysisApplied !==
                        'true'
                ) {
                    animateRing(
                        readinessFill,
                        document.getElementById(
                            'readinessValue'
                        ),
                        READINESS_CIRCUMFERENCE,
                        0,
                        1800
                    );
                }

            },
            300
        );
    }


    /* =========================================
       REVEAL OBSERVER
       ========================================= */

    if (
        'IntersectionObserver' in window
    ) {

        var observer =
            new IntersectionObserver(
                function (entries) {

                    entries.forEach(
                        function (entry) {

                            if (
                                entry.isIntersecting
                            ) {

                                entry.target.style
                                    .animationPlayState =
                                    'running';

                                observer.unobserve(
                                    entry.target
                                );
                            }
                        }
                    );

                },
                {
                    threshold: 0.1,
                    rootMargin:
                        '0px 0px -40px 0px'
                }
            );


        document
            .querySelectorAll('.reveal')
            .forEach(
                function (el) {

                    observer.observe(el);
                }
            );
    }


    /* =========================================
       INITIALIZATION
       ========================================= */

    if (
        document.readyState ===
        'loading'
    ) {

        document.addEventListener(
            'DOMContentLoaded',
            initRings
        );

    } else {

        initRings();
    }
    /* ============================================================
   RESUME ANALYSIS INTEGRATION
   ============================================================ */

document.addEventListener("DOMContentLoaded", () => {

    const API_BASE_URL =
        `${window.location.protocol}//${window.location.hostname}:8081`;
    const ANALYSIS_STATE_KEY = "hirepilotResumeAnalysis";

    /* ------------------------------------------------------------
       HELPERS
       ------------------------------------------------------------ */

    function getResumeUploadState() {
        try {
            const state = sessionStorage.getItem("hirepilotResumeUploadState");
            return state ? JSON.parse(state) : null;
        } catch (error) {
            console.error("Could not read resume upload state:", error);
            return null;
        }
    }

    function getResumeId() {
        const state = getResumeUploadState();

        if (!state || !state.resumeId) {
            return null;
        }

        return state.resumeId;
    }

    function getLoggedInUserId() {
        try {
            const storedUser = sessionStorage.getItem("hirepilotUser");
            const user = storedUser ? JSON.parse(storedUser) : null;
            return user && user.userId ? user.userId : null;
        } catch (error) {
            console.error("Could not read logged-in user:", error);
            return null;
        }
    }

    function saveLatestResumeState(resume) {
        sessionStorage.setItem(
            "hirepilotResumeUploadState",
            JSON.stringify({
                status: resume.processingStatus || "UPLOADED",
                fileName: resume.originalFilename,
                uploadTimestamp: resume.uploadTimestamp,
                processingStatus: resume.processingStatus,
                resumeId: resume.resumeId
            })
        );
    }

    function getMetricCard(labelText) {
        const cards = document.querySelectorAll(".metric-card");

        for (const card of cards) {
            const label = card.querySelector(".metric-card__label");

            if (
                label &&
                label.textContent.trim().toLowerCase() ===
                    labelText.toLowerCase()
            ) {
                return card;
            }
        }

        return null;
    }

    function updateMetric(label, value, hint) {
        const card = getMetricCard(label);

        if (!card) return;

        const valueElement = card.querySelector(".metric-card__value");
        const hintElement = card.querySelector(".metric-card__hint");

        if (valueElement) {
            valueElement.textContent = value;
        }

        if (hintElement) {
            hintElement.textContent = hint;
        }
    }

    function normalizeAnalysisList(value) {
        if (!Array.isArray(value)) {
            return [];
        }

        return value
            .filter(
                (item) =>
                    item !== null &&
                    item !== undefined &&
                    String(item).trim() !== ""
            )
            .map((item) => String(item));
    }

    function renderAnalysisText(id, value, emptyMessage) {
        const element = document.getElementById(id);

        if (!element) {
            return;
        }

        const text =
            value === null ||
            value === undefined ||
            String(value).trim() === ""
                ? emptyMessage
                : String(value);

        element.textContent = text;
        element.classList.toggle(
            "analysis-empty",
            text === emptyMessage
        );
    }

    function renderAnalysisList(id, values, emptyMessage) {
        const element = document.getElementById(id);

        if (!element) {
            return;
        }

        const items = normalizeAnalysisList(values);

        element.innerHTML = items.length
            ? items
                  .map(
                      (item) =>
                          `<div class="analysis-list__item">${escapeHtml(
                              item
                          )}</div>`
                  )
                  .join("")
            : `<span class="analysis-empty">${escapeHtml(
                  emptyMessage
              )}</span>`;
    }

    function renderAnalysisChips(id, values, emptyMessage) {
        const element = document.getElementById(id);

        if (!element) {
            return;
        }

        const items = normalizeAnalysisList(values);

        element.innerHTML = items.length
            ? items
                  .map(
                      (item) =>
                          `<span class="analysis-chip">${escapeHtml(
                              item
                          )}</span>`
                  )
                  .join("")
            : `<span class="analysis-empty">${escapeHtml(
                  emptyMessage
              )}</span>`;
    }

    function formatAnalysisDate(value) {
        if (!value) {
            return "Analysis date unavailable";
        }

        const date = new Date(value);

        if (Number.isNaN(date.getTime())) {
            return String(value);
        }

        return date.toLocaleDateString(undefined, {
            year: "numeric",
            month: "short",
            day: "numeric"
        });
    }

    function updateAnalysisMetadata(responseData, analysis, resumeScore) {
        const uploadState = getResumeUploadState();
        const filename =
            responseData.filename ||
            (uploadState && uploadState.fileName);
        const analysisDate =
            analysis.updatedAt ||
            analysis.createdAt;

        renderAnalysisText(
            "analysisFilename",
            filename,
            "Resume filename unavailable"
        );
        renderAnalysisText(
            "analysisDate",
            formatAnalysisDate(analysisDate),
            "Analysis date unavailable"
        );
        renderAnalysisText(
            "analysisResumeScore",
            resumeScore === null
                ? null
                : `${resumeScore}/100`,
            "—"
        );
    }

    /* ------------------------------------------------------------
       APPLY ANALYSIS TO DASHBOARD
       ------------------------------------------------------------ */

    function applyResumeAnalysis(responseData) {

    if (!responseData) return;

    // Backend returns the actual analysis inside responseData.analysis
    var analysis = responseData.analysis || responseData;

    // Get resume ID from the API response or upload state
    var resumeId = responseData.resumeId || getResumeId();

    if (!analysis) return;

        renderAnalysisText(
            "analysisCandidateName",
            analysis.candidateName,
            "Candidate name unavailable"
        );
        renderAnalysisText(
            "analysisExperienceLevel",
            analysis.experienceLevel,
            "Experience level unavailable"
        );
        renderAnalysisText(
            "analysisProfessionalSummary",
            analysis.professionalSummary,
            "No professional summary was identified."
        );
        renderAnalysisChips(
            "analysisTechnicalSkills",
            analysis.technicalSkills,
            "No technical skills were identified."
        );
        renderAnalysisChips(
            "analysisRecommendedRoles",
            analysis.recommendedRoles,
            "No recommended roles were identified."
        );
        renderAnalysisList(
            "analysisProjects",
            analysis.projects,
            "No projects were identified."
        );
        renderAnalysisList(
            "analysisStrengths",
            analysis.strengths,
            "No strengths were identified."
        );
        renderAnalysisList(
            "analysisEducation",
            analysis.education,
            "No education details were identified."
        );
        renderAnalysisList(
            "analysisCertifications",
            analysis.certifications,
            "No certifications were identified."
        );

        /* Resume Score */

        const resumeScore =
            typeof analysis.resumeScore === "number"
                ? analysis.resumeScore
                : null;

        updateAnalysisMetadata(
            responseData,
            analysis,
            resumeScore
        );

        if (resumeScore !== null) {
            updateMetric(
                "Resume Score",
                `${resumeScore}/100`,
                "AI-analyzed"
            );

            /* Readiness initially follows resume baseline.
               Later we will combine resume + interview + progress. */

            const readinessValue =
                document.getElementById("readinessValue");

            const readinessFill =
                document.getElementById("readinessFill");

            if (readinessFill) {
                readinessFill.dataset.analysisApplied = "true";
            }

            if (readinessValue) {
                readinessValue.textContent = `${resumeScore}%`;
            }

            if (readinessFill) {
                readinessFill.style.strokeDasharray =
                    `${READINESS_CIRCUMFERENCE}`;

                readinessFill.style.strokeDashoffset =
                    READINESS_CIRCUMFERENCE -
                    (resumeScore / 100) *
                        READINESS_CIRCUMFERENCE;
            }
        }

        /* Skill gaps */

        const skillGaps = Array.isArray(analysis.skillGaps)
            ? analysis.skillGaps
            : [];

        updateMetric(
            "Skill Gaps",
            skillGaps.length,
            skillGaps.length === 1
                ? "Gap identified"
                : "Gaps identified"
        );

        /* Interview still doesn't exist */

        updateMetric(
            "Interview Score",
            "—",
            "Complete your first interview"
        );

        updateMetric(
            "Learning Progress",
            "—",
            "Progress is not available yet"
        );

        /* --------------------------------------------------------
           SKILL GAP PANEL
           -------------------------------------------------------- */

        const skillGapPanel =
            document.querySelector("#skill-gap");

        if (skillGapPanel) {

            const emptyState =
                skillGapPanel.querySelector(".empty-state");

            if (emptyState) {

                if (skillGaps.length === 0) {

                    emptyState.innerHTML = `
                        <div class="empty-state__icon">
                            ✓
                        </div>

                        <p class="empty-state__text">
                            No major skill gaps were identified from your resume.
                        </p>
                    `;

                } else {

                    const visibleGaps = skillGaps.slice(0, 6);

                    emptyState.innerHTML = `
                        <div class="analysis-skill-list">

                            ${visibleGaps
                                .map(
                                    (gap, index) => `
                                    <div class="analysis-skill-item">

                                        <div class="analysis-skill-item__top">

                                            <span class="analysis-skill-number">
                                                ${String(index + 1).padStart(2, "0")}
                                            </span>

                                            <span class="analysis-skill-name">
                                                ${escapeHtml(gap)}
                                            </span>

                                        </div>

                                        <div class="analysis-skill-bar">
                                            <div
                                                class="analysis-skill-bar__fill"
                                                style="width: ${Math.max(
                                                    25,
                                                    80 - index * 8
                                                )}%"
                                            ></div>
                                        </div>

                                    </div>
                                `
                                )
                                .join("")}

                        </div>
                    `;
                }
            }
        }

        /* --------------------------------------------------------
           NEXT BEST ACTION
           -------------------------------------------------------- */

        const nextAction =
            document.querySelector(".next-action");

        if (nextAction) {

            const title =
                nextAction.querySelector(".next-action__title");

            const description =
                nextAction.querySelector(".next-action__desc");

            const button =
                nextAction.querySelector(".btn");

            if (title) {
                title.textContent = "Your resume is analyzed";
            }

            if (description) {
                description.textContent =
                    "Your profile is ready. Start your AI interview to discover how interview-ready you really are.";
            }

            if (button) {

                const span = button.querySelector("span");

                if (span) {
                    span.textContent = "Start AI Interview";
                }

                button.dataset.action = "start-interview";
            }
        }

        /* --------------------------------------------------------
           CACHE ANALYSIS FOR THIS SESSION
           -------------------------------------------------------- */

       if (resumeId) {

    sessionStorage.setItem(
        ANALYSIS_STATE_KEY,
        JSON.stringify({
            resumeId: resumeId,
            analysis: analysis
        })
    );
}

        loadSkillGapAnalysis();
    }

    /* ------------------------------------------------------------
       HTML ESCAPE
       ------------------------------------------------------------ */

    function escapeHtml(value) {

        if (value === null || value === undefined) {
            return "";
        }

        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#039;");
    }

    function renderSkillGapAnalysis(data) {
        const status = document.getElementById("skillGapStatus");
        const overview = document.getElementById("skillGapOverview");
        const content = document.getElementById("skillGapContent");
        const empty = document.getElementById("skillGapEmpty");
        const gaps = Array.isArray(data.skillsRequiringImprovement)
            ? data.skillsRequiringImprovement
            : [];
        const skills = Array.isArray(data.identifiedSkills)
            ? data.identifiedSkills
            : [];
        const strengths = Array.isArray(data.strongSkills)
            ? data.strongSkills
            : [];

        if (status) {
            status.hidden = true;
            status.classList.remove("skill-gap__status--error");
        }
        if (empty) empty.hidden = true;
        if (overview) overview.hidden = false;
        if (content) content.hidden = false;

        const role = document.getElementById("skillGapTargetRole");
        if (role) {
            role.textContent = data.targetRole
                ? `Target role: ${data.targetRole}`
                : "No target role selected";
        }

        const readiness = document.getElementById("skillGapReadiness");
        if (readiness) {
            readiness.textContent = Number.isFinite(data.readinessScore)
                ? `${data.readinessScore}%`
                : "Not assessed";
        }
        const readinessNote =
            document.getElementById("skillGapReadinessNote");
        if (readinessNote) {
            readinessNote.textContent = data.completedEvaluationCount
                ? "Calculated from completed interview evaluations"
                : "Complete an interview to establish a score";
        }

        const setText = (id, value) => {
            const element = document.getElementById(id);
            if (element) element.textContent = value;
        };
        setText("skillGapSkillCount", String(skills.length));
        setText(
            "skillGapEvaluationCount",
            String(data.completedEvaluationCount || 0)
        );
        const notice = document.getElementById("skillGapEvidenceNotice");
        if (notice) {
            notice.textContent = data.evidenceNotice || "";
            notice.hidden = !data.evidenceNotice;
        }

        const statusForSkill = (skill) => {
            const score = skill.interviewScore;
            const hasInterviewStrength =
                Array.isArray(skill.interviewStrengths) &&
                skill.interviewStrengths.length > 0;
            const hasInterviewWeakness =
                Array.isArray(skill.interviewWeaknesses) &&
                skill.interviewWeaknesses.length > 0;
            const gapObserved = gaps.some((gap) =>
                String(gap.name || "").toLowerCase() ===
                String(skill.name || "").toLowerCase()
            );
            if (Number.isFinite(score) && score < 76 ||
                    hasInterviewWeakness || gapObserved) {
                return "Needs Improvement";
            }
            if (Number.isFinite(score) && score >= 76 &&
                    hasInterviewStrength) {
                return "Strong";
            }
            return "Not Assessed";
        };
        const evidenceList = document.getElementById("skillGapEvidence");
        if (evidenceList) {
            evidenceList.innerHTML = skills.length
                ? skills.map((skill) => {
                    const hasScore =
                        Number.isFinite(skill.interviewScore);
                    const statusLabel = statusForSkill(skill);
                    const source = skill.resumeMentioned
                        ? "Resume-listed"
                        : "Interview evidence";
                    return `
                        <article class="skill-gap__evidence">
                          <div class="skill-gap__evidence-top">
                            <div>
                              <div class="skill-gap__evidence-name">${escapeHtml(skill.name)}</div>
                              <span class="skill-gap__evidence-meta">${source}${hasScore ? ` · Interview score ${skill.interviewScore}%` : ""}</span>
                            </div>
                            <span class="skill-gap__status-badge skill-gap__status-badge--${statusLabel === "Strong" ? "strong" : statusLabel === "Needs Improvement" ? "improve" : "unassessed"}">${statusLabel}</span>
                          </div>
                        </article>
                    `;
                }).join("")
                : '<p class="skill-gap__helper">No technical skills are available in the saved resume analysis or completed interview evaluations yet.</p>';
        }

        const strengthsList = document.getElementById("skillGapStrengths");
        if (strengthsList) {
            const groupedStrengths = strengths
                .filter((strength) => strength.source === "INTERVIEW")
                .map((strength) => {
                    const skill = skills.find((item) =>
                        String(item.name).toLowerCase() ===
                        String(strength.name).toLowerCase()
                    );
                    const evidence = skill &&
                        Array.isArray(skill.interviewStrengths)
                        ? [...new Set(skill.interviewStrengths)]
                        : [];
                    return { name: strength.name, evidence, skill };
                })
                .filter((strength) =>
                    strength.skill && statusForSkill(strength.skill) === "Strong"
                );
            strengthsList.innerHTML = groupedStrengths.length
                ? groupedStrengths.map((strength) => `
                    <details class="skill-gap__strength">
                      <summary>${escapeHtml(strength.name)}</summary>
                      ${strength.evidence.length
                        ? `<ul class="skill-gap__card-list">${strength.evidence.map((item) => `<li>${escapeHtml(item)}</li>`).join("")}</ul>`
                        : ""}
                    </details>
                `).join("")
                : '<p class="skill-gap__helper">No technical strengths have been directly demonstrated in completed interviews yet.</p>';
        }

        const improvementSection = document.getElementById(
            "skillGapImprovementsSection"
        );
        const cards = document.getElementById("skillGapCards");
        const additionalCards = document.getElementById(
            "skillGapAdditionalCards"
        );
        const allImprovements = document.getElementById(
            "skillGapAllImprovements"
        );
        const renderGap = (gap) => {
            const priority = String(gap.priority || "Low").toLowerCase();
            const evidence = Array.isArray(gap.interviewEvidence)
                ? [...new Set(gap.interviewEvidence)]
                : [];
            const topics = Array.isArray(gap.topicsToLearn)
                ? [...new Set(gap.topicsToLearn)].slice(0, 3)
                : [];
            const score = Number.isFinite(gap.interviewScore)
                ? `<span class="skill-gap__card-source">Interview score ${gap.interviewScore}%</span>`
                : "";
            const summary = gap.source === "INTERVIEW_EVALUATION"
                ? `${evidence.length} related interview observation${evidence.length === 1 ? "" : "s"} grouped here.`
                : gap.whyItMatters ||
                    "Confirm this resume-analysis flag against your target role.";
            return `
                <article class="skill-gap__card">
                  <div class="skill-gap__card-head">
                    <div>
                      <h5 class="skill-gap__card-title">${escapeHtml(gap.name)}</h5>
                      ${score}
                    </div>
                    <span class="skill-gap__badge skill-gap__badge--${escapeHtml(priority)}">${escapeHtml(gap.priority || "Low")}</span>
                  </div>
                  <p>${escapeHtml(summary)}</p>
                  ${topics.length ? `<p><strong>Topics to learn</strong></p><ul class="skill-gap__card-list">${topics.map((item) => `<li>${escapeHtml(item)}</li>`).join("")}</ul>` : ""}
                </article>
            `;
        };
        if (improvementSection) {
            improvementSection.hidden = false;
        }
        if (cards) {
            cards.innerHTML = gaps.length
                ? gaps.slice(0, 5).map(renderGap).join("")
                : '<p class="skill-gap__helper">No improvement areas were identified in the available evidence. Unmentioned skills remain unassessed.</p>';
        }
        if (allImprovements) {
            allImprovements.hidden = gaps.length <= 5;
        }
        if (additionalCards) {
            additionalCards.innerHTML = gaps.slice(5).map(renderGap).join("");
        }

        updateMetric(
            "Skill Gaps",
            gaps.length,
            gaps.length === 1 ? "Area to review" : "Areas to review"
        );
        const detailedEvidence = document.getElementById(
            "skillGapDetailedEvidenceList"
        );
        if (detailedEvidence) {
            const evidenceGaps = gaps.filter((gap) =>
                gap.source === "INTERVIEW_EVALUATION" &&
                Array.isArray(gap.interviewEvidence) &&
                gap.interviewEvidence.length
            );
            detailedEvidence.innerHTML = evidenceGaps.length
                ? evidenceGaps.map((gap) => {
                    const counts = new Map();
                    gap.interviewEvidence.forEach((item) =>
                        counts.set(item, (counts.get(item) || 0) + 1)
                    );
                    const prompts = Array.isArray(gap.practicalExercises)
                        ? [...new Set(gap.practicalExercises)].map((item) =>
                            item.replace(
                                /^Re-answer this evaluated interview question:\s*/i,
                                ""
                            )
                        )
                        : [];
                    return `
                        <article class="skill-gap__detail">
                          <strong>${escapeHtml(gap.name)}</strong>
                          <ul class="skill-gap__card-list">${[...counts.entries()].map(([item, count]) => `<li>${escapeHtml(item)}${count > 1 ? ` (observed in ${count} evaluations)` : ""}</li>`).join("")}</ul>
                          ${prompts.length ? `<p class="skill-gap__helper">Related interview prompts</p><ul class="skill-gap__card-list">${prompts.map((item) => `<li>${escapeHtml(item)}</li>`).join("")}</ul>` : ""}
                        </article>
                    `;
                }).join("")
                : '<p class="skill-gap__helper">No detailed interview observations are available yet.</p>';
        }
        if (data.completedEvaluationCount && data.readinessScore !== null) {
            updateMetric(
                "Interview Score",
                `${data.readinessScore}%`,
                `${data.completedEvaluationCount} completed evaluations`
            );
        }
    }

    async function loadSkillGapAnalysis() {
        const status = document.getElementById("skillGapStatus");
        const refreshButton = document.getElementById(
            "refreshSkillGapAnalysis"
        );
        const userId = getLoggedInUserId();
        if (!userId) {
            if (status) {
                status.hidden = false;
                status.textContent = "Log in to view your skill gap analysis.";
                status.classList.add("skill-gap__status--error");
            }
            return;
        }

        if (status) {
            status.hidden = false;
            status.textContent = "Loading saved resume and interview evidence...";
            status.classList.remove("skill-gap__status--error");
        }
        if (refreshButton) refreshButton.disabled = true;

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/skill-gap-analysis/users/${encodeURIComponent(userId)}`,
                { credentials: "include" }
            );
            const result = await response.json();
            if (!response.ok) {
                throw new Error(
                    result.message ||
                    result.error ||
                    `Skill gap analysis failed (${response.status})`
                );
            }
            renderSkillGapAnalysis(result);
        } catch (error) {
            console.error("Could not load skill gap analysis:", error);
            if (status) {
                status.hidden = false;
                status.textContent = error.message ||
                    "Skill gap analysis could not be loaded.";
                status.classList.add("skill-gap__status--error");
            }
        } finally {
            if (refreshButton) refreshButton.disabled = false;
        }
    }

    const refreshSkillGapButton = document.getElementById(
        "refreshSkillGapAnalysis"
    );
    if (refreshSkillGapButton) {
        refreshSkillGapButton.addEventListener(
            "click",
            loadSkillGapAnalysis
        );
    }

    let currentCareerRoadmap = null;
    const careerRoadmapStatus = document.getElementById(
        "careerRoadmapStatus"
    );
    const careerRoadmapOverview = document.getElementById(
        "careerRoadmapOverview"
    );
    const careerRoadmapPhases = document.getElementById(
        "careerRoadmapPhases"
    );
    const careerRoadmapEmpty = document.getElementById(
        "careerRoadmapEmpty"
    );
    const refreshCareerRoadmapButton = document.getElementById(
        "refreshCareerRoadmap"
    );

    function renderCareerRoadmap(data) {
        currentCareerRoadmap = data;
        if (careerRoadmapStatus) {
            careerRoadmapStatus.hidden = true;
            careerRoadmapStatus.classList.remove("roadmap__status--error");
        }
        if (careerRoadmapEmpty) careerRoadmapEmpty.hidden = true;
        if (careerRoadmapOverview) careerRoadmapOverview.hidden = false;
        if (careerRoadmapPhases) careerRoadmapPhases.hidden = false;

        const percentage = Math.max(
            0,
            Math.min(100, Number(data.completionPercentage) || 0)
        );
        const setText = (id, value) => {
            const element = document.getElementById(id);
            if (element) element.textContent = value;
        };
        setText("careerRoadmapCompletion", `${percentage}%`);
        setText("careerRoadmapRole", `Target role: ${data.targetRole}`);
        setText(
            "careerRoadmapProgressCount",
            `${data.completedMilestones} of ${data.totalMilestones} milestones completed`
        );
        setText(
            "careerRoadmapNext",
            data.nextMilestone
                ? `Continue with: ${data.nextMilestone}`
                : "All roadmap milestones are complete."
        );
        const progress = document.getElementById("careerRoadmapProgress");
        if (progress) progress.setAttribute("aria-valuenow", String(percentage));
        const progressFill = document.getElementById(
            "careerRoadmapProgressFill"
        );
        if (progressFill) progressFill.style.width = `${percentage}%`;

        const evidence = document.getElementById("careerRoadmapEvidence");
        if (evidence) {
            evidence.hidden = false;
            evidence.textContent = data.resumeAnalysisAvailable
                ? `Personalized with saved resume analysis and ${data.completedEvaluationCount} completed interview evaluations.`
                : "Starter roadmap based on your selected role. Saved resume analysis and interview evaluations will make future refreshes more personalized.";
        }

        if (careerRoadmapPhases) {
            careerRoadmapPhases.innerHTML = Array.isArray(data.phases)
                ? data.phases.map((phase, index) => {
                    const priority = String(phase.priority || "Medium")
                        .toLowerCase()
                        .replace(/[^a-z-]/g, "");
                    const topics = Array.isArray(phase.topics)
                        ? phase.topics
                        : [];
                    const milestones = Array.isArray(phase.milestones)
                        ? phase.milestones
                        : [];
                    return `
                        <section class="roadmap__phase">
                          <div class="roadmap__phase-head">
                            <div>
                              <span class="roadmap__phase-number">PHASE ${String(index + 1).padStart(2, "0")}</span>
                              <h4>${escapeHtml(phase.title)}</h4>
                            </div>
                            <span class="roadmap__priority roadmap__priority--${priority}">${escapeHtml(phase.priority || "Medium")} priority</span>
                          </div>
                          <p class="roadmap__phase-description">${escapeHtml(phase.description)}</p>
                          <div class="roadmap__topics" aria-label="Topics to learn">
                            ${topics.map((topic) => `<span class="roadmap__topic">${escapeHtml(topic)}</span>`).join("")}
                          </div>
                          <div class="roadmap__milestones">
                            ${milestones.map((milestone) => `
                              <label class="roadmap__milestone${milestone.completed ? " roadmap__milestone--complete" : ""}">
                                <input type="checkbox" data-roadmap-milestone="${escapeHtml(milestone.id)}" ${milestone.completed ? "checked" : ""} aria-label="Mark ${escapeHtml(milestone.title)} completed">
                                <span>${escapeHtml(milestone.title)}</span>
                              </label>
                            `).join("")}
                          </div>
                        </section>
                    `;
                }).join("")
                : "";
        }
    }

    function showCareerRoadmapError(error) {
        if (currentCareerRoadmap) {
            renderCareerRoadmap(currentCareerRoadmap);
        } else {
            if (careerRoadmapOverview) careerRoadmapOverview.hidden = true;
            if (careerRoadmapPhases) careerRoadmapPhases.hidden = true;
            if (careerRoadmapEmpty &&
                    String(error.message).toLowerCase().includes("target role")) {
                careerRoadmapEmpty.hidden = false;
            }
        }
        if (careerRoadmapStatus) {
            careerRoadmapStatus.hidden = false;
            careerRoadmapStatus.textContent = error.message ||
                "Your career roadmap could not be loaded.";
            careerRoadmapStatus.classList.add("roadmap__status--error");
        }
    }

    async function loadCareerRoadmap(refresh) {
        const userId = getLoggedInUserId();
        if (!userId) {
            showCareerRoadmapError(
                new Error("Log in to view your career roadmap.")
            );
            return;
        }

        if (careerRoadmapStatus) {
            careerRoadmapStatus.hidden = false;
            careerRoadmapStatus.textContent = refresh
                ? "Refreshing your roadmap from saved profile and interview data..."
                : "Loading your personalized roadmap...";
            careerRoadmapStatus.classList.remove("roadmap__status--error");
        }
        if (refreshCareerRoadmapButton) {
            refreshCareerRoadmapButton.disabled = true;
        }

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/roadmap${refresh ? "/refresh" : ""}`,
                {
                    method: refresh ? "POST" : "GET",
                    credentials: "include"
                }
            );
            const result = await response.json();
            if (!response.ok) {
                throw new Error(
                    result.message ||
                    result.error ||
                    `Career roadmap failed (${response.status})`
                );
            }
            renderCareerRoadmap(result);
        } catch (error) {
            console.error("Could not load career roadmap:", error);
            showCareerRoadmapError(error);
        } finally {
            if (refreshCareerRoadmapButton) {
                refreshCareerRoadmapButton.disabled = false;
            }
        }
    }

    if (refreshCareerRoadmapButton) {
        refreshCareerRoadmapButton.addEventListener(
            "click",
            () => loadCareerRoadmap(true)
        );
    }

    if (careerRoadmapPhases) {
        careerRoadmapPhases.addEventListener("change", async (event) => {
            const input = event.target.closest("[data-roadmap-milestone]");
            if (!input) return;

            input.disabled = true;
            try {
                const response = await fetch(
                    `${API_BASE_URL}/api/roadmap/milestones/${encodeURIComponent(input.dataset.roadmapMilestone)}`,
                    {
                        method: "PUT",
                        credentials: "include",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify({ completed: input.checked })
                    }
                );
                const result = await response.json();
                if (!response.ok) {
                    throw new Error(
                        result.message ||
                        result.error ||
                        `Milestone update failed (${response.status})`
                    );
                }
                renderCareerRoadmap(result);
            } catch (error) {
                console.error("Could not update roadmap milestone:", error);
                showCareerRoadmapError(error);
            }
        });
    }

    const progressTrackingStatus = document.getElementById(
        "progressTrackingStatus"
    );
    const progressTrackingContent = document.getElementById(
        "progressTrackingContent"
    );

    function formatProgressScore(value) {
        if (value === null || value === undefined || value === "") {
            return "Not available yet";
        }
        const score = Number(value);
        if (!Number.isFinite(score)) return "Not available yet";
        return `${Number.isInteger(score) ? score : score.toFixed(1)}%`;
    }

    function formatInterviewScore(value) {
        if (value === null || value === undefined || value === "") {
            return "Not available yet";
        }
        const score = Number(value);
        if (!Number.isFinite(score) || score < 0 || score > 10) {
            return "Not available yet";
        }
        return `${score.toFixed(1)}/10`;
    }

    function formatProgressDate(value) {
        if (!value) return "Not available";
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) return "Not available";
        return date.toLocaleString([], {
            dateStyle: "medium",
            timeStyle: "short"
        });
    }

    function progressStat(label, value) {
        return `
            <div class="progress__stat-row">
              <span>${escapeHtml(label)}</span>
              <strong>${escapeHtml(value)}</strong>
            </div>
        `;
    }

    function progressList(items, renderItem) {
        const values = Array.isArray(items) ? items : [];
        return values.length
            ? `<ul class="progress__card-list">${values.map(renderItem).join("")}</ul>`
            : '<p class="progress__card-empty">No recorded items yet.</p>';
    }

    function progressBar(percent, label) {
        if (percent === null || percent === undefined
                || !Number.isFinite(Number(percent))) {
            return "";
        }
        const value = Math.max(0, Math.min(100, Number(percent)));
        return `
            <div class="progress__inline-track" role="progressbar"
                 aria-label="${escapeHtml(label)}"
                 aria-valuemin="0" aria-valuemax="100"
                 aria-valuenow="${value}">
              <div class="progress__inline-fill" style="width:${value}%"></div>
            </div>
        `;
    }

    function renderResumeProgress(resume) {
        if (!resume || !resume.resumeUploaded) {
            return `
                <article class="progress__card">
                  <div class="progress__card-header">
                    <h4>Resume analysis</h4>
                    <span class="progress__badge">Not started</span>
                  </div>
                  <p class="progress__card-empty">No resume has been uploaded yet.</p>
                </article>
            `;
        }
        const latestUpload = resume.latestUploadedResume;
        const latestAnalysis = resume.latestAnalyzedResume;
        const latestUploadAnalyzed = Boolean(
            latestUpload && latestUpload.analyzedAt
        );
        return `
            <article class="progress__card">
              <div class="progress__card-header">
                <h4>Resume analysis</h4>
                <span class="progress__badge${latestUploadAnalyzed ? " progress__badge--complete" : ""}">
                  ${latestUploadAnalyzed ? "Latest analyzed" : "Analysis pending"}
                </span>
              </div>
              <div class="progress__stat-list">
                ${progressStat("Latest upload", latestUpload && latestUpload.fileName || "Not available")}
                ${progressStat("Upload status", latestUpload && latestUpload.processingStatus || "Not available")}
                ${progressStat("Latest analyzed resume", latestAnalysis && latestAnalysis.fileName || "Not available yet")}
                ${progressStat("Readiness score", formatProgressScore(latestAnalysis && latestAnalysis.readinessScore))}
                ${progressStat("Analyzed on", formatProgressDate(latestAnalysis && latestAnalysis.analyzedAt))}
              </div>
            </article>
        `;
    }

    function renderInterviewProgress(interview) {
        const value = interview || {};
        const recent = Array.isArray(value.recentPerformance)
            ? value.recentPerformance
            : [];
        return `
            <article class="progress__card">
              <div class="progress__card-header">
                <h4>AI interview performance</h4>
                <span class="progress__badge">${value.completedSessions || 0} completed</span>
              </div>
              <div class="progress__stat-list">
                ${progressStat("Completed sessions", String(value.completedSessions || 0))}
                ${progressStat("Total sessions", String(value.totalSessions || 0))}
                ${progressStat("Evaluated answers", String(value.evaluatedAnswers || 0))}
                ${progressStat("Average completed evaluation", formatInterviewScore(value.averageEvaluationScore))}
              </div>
              ${value.completedSessions === 0 && value.evaluatedAnswers > 0
                ? '<p class="progress__card-copy">Answers may be evaluated before an interview session is complete. Evaluated answers are counted separately from completed sessions.</p>'
                : ""}
              <h5 class="progress__subheading">Recent performance</h5>
              ${progressList(recent, (item) => `
                <li>
                  ${escapeHtml(item.targetRole || "Completed interview")}
                  <span class="progress__priority">${escapeHtml(formatInterviewScore(item.score))}</span>
                  <span class="progress__priority">${escapeHtml(formatProgressDate(item.completedAt))}</span>
                </li>
              `)}
            </article>
        `;
    }

    function renderSkillGapProgress(skillGap) {
        if (!skillGap) {
            return `
                <article class="progress__card">
                  <div class="progress__card-header"><h4>Skill Gap Analysis</h4></div>
                  <p class="progress__card-empty">Skill Gap Analysis is not available until resume analysis data exists.</p>
                </article>
            `;
        }
        const skills = Array.isArray(skillGap.identifiedSkills)
            ? skillGap.identifiedSkills.slice(0, 5)
            : [];
        const strong = Array.isArray(skillGap.strongSkills)
            ? skillGap.strongSkills
                .map((skill) => typeof skill === "string"
                    ? skill
                    : skill && skill.name)
                .filter((name) => typeof name === "string" && name.trim())
            : [];
        const improvements = Array.isArray(skillGap.improvementAreas)
            ? skillGap.improvementAreas.slice(0, 4)
            : [];
        return `
            <article class="progress__card">
              <div class="progress__card-header">
                <h4>Skill Gap Analysis</h4>
                <span class="progress__badge">Existing readiness</span>
              </div>
              <div class="progress__stat-list">
                ${progressStat("Readiness score", formatProgressScore(skillGap.readinessScore))}
                ${progressStat("Identified technical skills", String((skillGap.identifiedSkills || []).length))}
              </div>
              <h5 class="progress__subheading">Strong skills</h5>
              ${progressList(strong, (name) => `<li>${escapeHtml(name)}</li>`)}
              <h5 class="progress__subheading">Improvement areas</h5>
              ${progressList(improvements, (area) => `
                <li>${escapeHtml(area.name)}
                  ${area.priority ? `<span class="progress__priority">${escapeHtml(area.priority)} priority</span>` : ""}
                </li>
              `)}
              ${skills.length ? `<p class="progress__priority">Also identified: ${skills.map(escapeHtml).join(", ")}</p>` : ""}
            </article>
        `;
    }

    function renderRoadmapProgress(roadmap) {
        if (!roadmap) {
            return `
                <article class="progress__card">
                  <div class="progress__card-header"><h4>Career roadmap</h4></div>
                  <p class="progress__card-empty">No saved career roadmap is available yet.</p>
                </article>
            `;
        }
        const hasMilestones = Number(roadmap.totalMilestones) > 0;
        return `
            <article class="progress__card">
              <div class="progress__card-header">
                <h4>Career roadmap</h4>
                <span class="progress__badge">Saved roadmap</span>
              </div>
              ${hasMilestones
                ? `<div class="progress__stat-list">
                     ${progressStat("Completed milestones", `${roadmap.completedMilestones} of ${roadmap.totalMilestones}`)}
                     ${progressStat("Completion", formatProgressScore(roadmap.completionPercentage))}
                   </div>
                   ${progressBar(roadmap.completionPercentage, "Career roadmap completion")}`
                : '<p class="progress__card-empty">No milestones are available in this roadmap.</p>'}
              <p class="progress__card-copy">Next milestone: ${escapeHtml(
                  hasMilestones
                      ? roadmap.nextMilestone || "All milestones completed"
                      : "Not available"
              )}</p>
            </article>
        `;
    }

    function renderPreparationProgress(preparation) {
        if (!preparation) {
            return `
                <article class="progress__card">
                  <div class="progress__card-header"><h4>Preparation Hub</h4></div>
                  <p class="progress__card-empty">Preparation progress is not available yet.</p>
                </article>
            `;
        }
        if (Number(preparation.totalTopics) === 0) {
            return `
                <article class="progress__card">
                  <div class="progress__card-header"><h4>Preparation Hub</h4></div>
                  <p class="progress__card-empty">No learning topics are currently recommended.</p>
                </article>
            `;
        }
        return `
            <article class="progress__card">
              <div class="progress__card-header">
                <h4>Preparation Hub</h4>
                <span class="progress__badge">Learning progress</span>
              </div>
              <div class="progress__stat-list">
                ${progressStat("Completed topics", `${preparation.completedTopics} of ${preparation.totalTopics}`)}
                ${progressStat("Remaining topics", String(preparation.remainingTopics))}
                ${progressStat("Completion", formatProgressScore(preparation.completionPercentage))}
              </div>
              ${progressBar(preparation.completionPercentage, "Preparation topic completion")}
            </article>
        `;
    }

    function renderRecentProgressActivity(activities) {
        const container = document.getElementById("progressActivityList");
        if (!container) return;
        const recent = Array.isArray(activities) ? activities : [];
        container.innerHTML = recent.length
            ? `<ul class="progress__activity-list">${recent.map((activity) => `
                <li class="progress__activity-item">
                  <div>
                    <strong>${escapeHtml(activity.title || "Activity")}</strong>
                    ${activity.detail ? `<p>${escapeHtml(activity.detail)}</p>` : ""}
                  </div>
                  <time datetime="${escapeHtml(activity.occurredAt)}">${escapeHtml(formatProgressDate(activity.occurredAt))}</time>
                </li>
            `).join("")}</ul>`
            : '<p class="progress__card-empty">No recent activity has been recorded yet.</p>';
    }

    function renderProgressTracking(data) {
        if (progressTrackingStatus) {
            progressTrackingStatus.hidden = true;
            progressTrackingStatus.classList.remove(
                "progress__status--error"
            );
        }
        if (progressTrackingContent) {
            progressTrackingContent.hidden = false;
        }

        const percentage = data.overallProgressPercentage;
        const overallValue = document.getElementById("progressOverallValue");
        const overallTrack = document.getElementById("progressOverallTrack");
        const overallFill = document.getElementById("progressOverallFill");
        if (overallValue) {
            overallValue.textContent = percentage === null
                    || percentage === undefined
                ? "Not available yet"
                : `${percentage}%`;
        }
        if (overallTrack && overallFill) {
            const available = percentage !== null
                && percentage !== undefined
                && Number.isFinite(Number(percentage));
            overallTrack.hidden = !available;
            if (available) {
                const safePercentage = Math.max(
                    0, Math.min(100, Number(percentage))
                );
                overallTrack.setAttribute(
                    "aria-valuenow",
                    String(safePercentage)
                );
                overallFill.style.width = `${safePercentage}%`;
            }
        }
        const description = document.getElementById(
            "progressOverallDescription"
        );
        if (description) {
            description.textContent =
                "Equal-weight mean of available percentages: latest resume analysis completion (0 or 100), completed interview evaluation converted from 0-10, existing Skill Gap readiness, roadmap completion and learning-topic completion. Measures without data are excluded.";
        }
        const measureCount = document.getElementById(
            "progressMeasureCount"
        );
        if (measureCount) {
            measureCount.textContent = data.contributingMeasures
                ? `Based on ${data.contributingMeasures} available module measures.`
                : "No module measures are available yet.";
        }

        const learningProgressValue = document.getElementById(
            "dashboardLearningProgressValue"
        );
        const learningProgressHint = document.getElementById(
            "dashboardLearningProgressHint"
        );
        const preparation = data.preparation;
        if (learningProgressValue && learningProgressHint) {
            if (preparation && preparation.totalTopics > 0
                    && preparation.completionPercentage !== null
                    && preparation.completionPercentage !== undefined) {
                learningProgressValue.textContent =
                    `${preparation.completionPercentage}%`;
                learningProgressHint.textContent =
                    `${preparation.completedTopics} of ${preparation.totalTopics} topics completed`;
            } else {
                learningProgressValue.textContent = "—";
                learningProgressHint.textContent =
                    "No learning topics available";
            }
        }

        const cards = document.getElementById("progressModuleCards");
        if (cards) {
            cards.innerHTML = [
                renderResumeProgress(data.resume),
                renderInterviewProgress(data.interview),
                renderSkillGapProgress(data.skillGap),
                renderRoadmapProgress(data.roadmap),
                renderPreparationProgress(data.preparation)
            ].join("");
        }
        renderRecentProgressActivity(data.recentActivities);
    }

    function showProgressTrackingError(error) {
        if (!progressTrackingStatus) return;
        progressTrackingStatus.hidden = false;
        progressTrackingStatus.textContent = error.message
            || "Progress data could not be loaded.";
        progressTrackingStatus.classList.add("progress__status--error");
    }

    async function loadProgressTracking() {
        if (progressTrackingStatus) {
            progressTrackingStatus.hidden = false;
            progressTrackingStatus.textContent = "Loading your progress...";
            progressTrackingStatus.classList.remove(
                "progress__status--error"
            );
        }
        try {
            const response = await fetch(
                `${API_BASE_URL}/api/progress`,
                { credentials: "include" }
            );
            const result = await response.json();
            if (!response.ok) {
                throw new Error(
                    result.message ||
                    result.error ||
                    `Progress tracking failed (${response.status})`
                );
            }
            renderProgressTracking(result);
            window.dispatchEvent(new CustomEvent(
                "hirepilot:recent-activities",
                { detail: result.recentActivities }
            ));
        } catch (error) {
            console.error("Could not load progress tracking:", error);
            showProgressTrackingError(error);
        }
    }

    const preparationStatus = document.getElementById("preparationStatus");
    const preparationContent = document.getElementById("preparationContent");
    const preparationTopics = document.getElementById("preparationTopics");

    function renderPreparationHub(data) {
        if (preparationStatus) {
            preparationStatus.hidden = true;
            preparationStatus.classList.remove("preparation__status--error");
        }
        if (preparationContent) preparationContent.hidden = false;
        if (preparationTopics) {
            preparationTopics.innerHTML = Array.isArray(data.topics) &&
                    data.topics.length
                ? data.topics.map((topic) => {
                    const priority = String(topic.priority || "Low")
                        .toLowerCase()
                        .replace(/[^a-z-]/g, "");
                    const resources = Array.isArray(topic.resources)
                        ? topic.resources
                        : [];
                    return `
                        <article class="preparation__topic${topic.completed ? " preparation__topic--completed" : ""}">
                          <div class="preparation__topic-head">
                            <h4>${escapeHtml(topic.name)}</h4>
                            <span class="roadmap__priority roadmap__priority--${priority}">${escapeHtml(topic.priority || "Low")} priority</span>
                          </div>
                          <p class="preparation__description">${escapeHtml(topic.description)}</p>
                          <div class="preparation__resources">
                            <strong>Learning resources</strong>
                            ${resources.map((resource) => `
                              <a href="${escapeHtml(resource.url)}" target="_blank" rel="noopener noreferrer">${escapeHtml(resource.title)}</a>
                            `).join("")}
                          </div>
                          <label class="preparation__completion">
                            <input type="checkbox" data-preparation-topic="${escapeHtml(topic.name)}" ${topic.completed ? "checked" : ""}>
                            <span>${topic.completed ? "Completed" : "Pending"}</span>
                          </label>
                        </article>
                    `;
                }).join("")
                : '<p class="preparation__empty">No preparation topics were found in your current skill gap analysis.</p>';
        }

        const total = Number(data.totalTopics) || 0;
        const completed = Number(data.completedTopics) || 0;
        const percentage = Math.max(
            0,
            Math.min(100, Number(data.completionPercentage) || 0)
        );
        const setText = (id, value) => {
            const element = document.getElementById(id);
            if (element) element.textContent = value;
        };
        setText("preparationTotal", String(total));
        setText("preparationCompleted", String(completed));
        setText("preparationPercentage", `${percentage}%`);
        const progress = document.getElementById("preparationProgress");
        if (progress) progress.setAttribute("aria-valuenow", String(percentage));
        const fill = document.getElementById("preparationProgressFill");
        if (fill) fill.style.width = `${percentage}%`;
    }

    function showPreparationError(error) {
        if (preparationStatus) {
            preparationStatus.hidden = false;
            preparationStatus.textContent = error.message ||
                "Preparation topics could not be loaded.";
            preparationStatus.classList.add("preparation__status--error");
        }
    }

    async function loadPreparationHub() {
        if (!getLoggedInUserId()) {
            showPreparationError(
                new Error("Log in to view your preparation topics.")
            );
            return;
        }
        if (preparationStatus) {
            preparationStatus.hidden = false;
            preparationStatus.textContent =
                "Loading your recommended topics...";
            preparationStatus.classList.remove(
                "preparation__status--error"
            );
        }
        try {
            const response = await fetch(
                `${API_BASE_URL}/api/preparation`,
                { credentials: "include" }
            );
            const result = await response.json();
            if (!response.ok) {
                throw new Error(
                    result.message ||
                    result.error ||
                    `Preparation Hub failed (${response.status})`
                );
            }
            renderPreparationHub(result);
        } catch (error) {
            console.error("Could not load Preparation Hub:", error);
            showPreparationError(error);
        }
    }

    if (preparationTopics) {
        preparationTopics.addEventListener("change", async (event) => {
            const input = event.target.closest("[data-preparation-topic]");
            if (!input) return;

            const completed = input.checked;
            input.disabled = true;
            try {
                const response = await fetch(
                    `${API_BASE_URL}/api/preparation/topics/completion`,
                    {
                        method: "PUT",
                        credentials: "include",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify({
                            topicName: input.dataset.preparationTopic,
                            completed
                        })
                    }
                );
                const result = await response.json();
                if (!response.ok) {
                    throw new Error(
                        result.message ||
                        result.error ||
                        `Topic update failed (${response.status})`
                    );
                }
                renderPreparationHub(result);
            } catch (error) {
                console.error("Could not update preparation topic:", error);
                input.checked = !completed;
                input.disabled = false;
                showPreparationError(error);
            }
        });
    }

    loadProgressTracking();
    loadPreparationHub();
    loadCareerRoadmap(false);

    /* ------------------------------------------------------------
       ANALYZE RESUME
       ------------------------------------------------------------ */

    async function analyzeResume(showError = true) {

        const resumeId = getResumeId();

        if (!resumeId) {

            if (showError) {
                alert(
                    "Please upload your resume first."
                );
            }

            return;
        }

        const nextAction =
            document.querySelector(".next-action");

        const button =
            nextAction
                ? nextAction.querySelector(".btn")
                : null;

        const buttonText =
            button
                ? button.querySelector("span")
                : null;

        if (button) {
            button.disabled = true;
        }

        if (buttonText) {
            buttonText.textContent = "Analyzing...";
        }

        try {

            const response = await fetch(
                `${API_BASE_URL}/api/resumes/${resumeId}/analyze`,
                { credentials: "include" }
            );

            const result = await response.json();

            if (!response.ok) {

                throw new Error(
                    result.message ||
                    result.error ||
                    `Analysis failed (${response.status})`
                );
            }

            applyResumeAnalysis(result);

        } catch (error) {

            console.error(
                "Resume analysis failed:",
                error
            );

            if (buttonText) {
                buttonText.textContent = "Analyze Resume";
            }

            if (button) {
                button.disabled = false;
            }

            if (showError) {
                alert(
                    `Resume analysis failed.\n\n${error.message}`
                );
            }

            return;
        }

        if (button) {
            button.disabled = false;
        }
    }

    /* ------------------------------------------------------------
       ANALYZE BUTTON
       ------------------------------------------------------------ */

    const nextActionButton =
        document.querySelector(
            ".next-action .btn"
        );

    if (nextActionButton) {

        nextActionButton.addEventListener(
            "click",
            () => {

                const action =
                    nextActionButton.dataset.action;

                if (action === "start-interview") {

                    window.location.href = "interview.html";

                    return;
                }

                analyzeResume();
            }
        );
    }

    function restoreCachedAnalysis() {
        try {
            const cached =
                sessionStorage.getItem(
                    ANALYSIS_STATE_KEY
                );
            const resumeId = getResumeId();

            if (!cached || !resumeId) {
                return false;
            }

            const parsed = JSON.parse(cached);

            if (
                parsed.resumeId &&
                String(parsed.resumeId) === String(resumeId)
            ) {
                console.log(
                    "Restoring cached resume analysis."
                );
                applyResumeAnalysis(parsed.analysis);
                return true;
            }
        } catch (error) {
            console.warn(
                "Could not restore cached resume analysis:",
                error
            );
        }

        return false;
    }

    async function loadLatestResume() {
        const userId = getLoggedInUserId();

        if (!userId) {
            console.error(
                "Cannot retrieve the latest resume without a logged-in user."
            );
            loadSkillGapAnalysis();
            return;
        }

        try {
            const response = await fetch(
                `${API_BASE_URL}/api/resumes/user/${encodeURIComponent(
                    userId
                )}/latest`,
                { credentials: "include" }
            );

            if (response.status === 404) {
                sessionStorage.removeItem("hirepilotResumeUploadState");
                sessionStorage.removeItem(ANALYSIS_STATE_KEY);
                loadSkillGapAnalysis();
                return;
            }

            const result = await response.json();

            if (!response.ok) {
                throw new Error(
                    result.message ||
                    result.error ||
                    `Latest resume lookup failed (${response.status})`
                );
            }

            if (!result.resumeId) {
                throw new Error(
                    "Latest resume response did not include a resume ID."
                );
            }

            saveLatestResumeState(result);

            if (!restoreCachedAnalysis()) {
                await analyzeResume(false);
            }
        } catch (error) {
            console.error(
                "Could not load the latest resume:",
                error
            );
        }
    }

    loadLatestResume();

});

})();

(function () {
    "use strict";

    const API_BASE_URL =
        `${window.location.protocol}//${window.location.hostname}:8081`;
    const searchButton = document.getElementById("dashboardSearchButton");
    const searchDialog = document.getElementById("dashboardSearchDialog");
    const searchInput = document.getElementById("dashboardSearchInput");
    const searchResults = document.getElementById("dashboardSearchResults");
    const searchEmpty = document.getElementById("dashboardSearchEmpty");
    const closeSearchButton = document.getElementById("closeDashboardSearch");
    const notificationButton = document.getElementById(
        "dashboardNotificationsButton"
    );
    const notificationPanel = document.getElementById("notificationPanel");
    const notificationIndicator = document.getElementById(
        "notificationIndicator"
    );
    const unreadNotifications = document.getElementById(
        "unreadNotifications"
    );
    const readNotifications = document.getElementById("readNotifications");
    const notificationEmpty = document.getElementById("notificationEmpty");
    const markAllReadButton = document.getElementById(
        "markAllNotificationsRead"
    );
    const profileMenu = document.getElementById("profileMenu");
    const profileTriggers = [
        document.getElementById("headerAvatar"),
        document.getElementById("sidebarProfileButton")
    ].filter(Boolean);
    const logoutButtons = [
        document.getElementById("profileLogoutButton"),
        document.getElementById("settingsLogoutButton")
    ].filter(Boolean);
    const logoutError = document.getElementById("logoutError");
    const settingsLogoutError = document.getElementById(
        "settingsLogoutError"
    );
    const destinations = [
        {
            label: "Resume Analyzer",
            keywords: "resume analysis upload",
            target: "#resume-analysis",
            type: "Dashboard section"
        },
        {
            label: "AI Interview",
            keywords: "interview practice answers",
            target: "interview.html",
            type: "Module"
        },
        {
            label: "Skill Gap Analysis",
            keywords: "skills strengths improvement",
            target: "#skill-gap",
            type: "Dashboard section"
        },
        {
            label: "Career Roadmap",
            keywords: "career milestones roadmap",
            target: "#roadmap",
            type: "Dashboard section"
        },
        {
            label: "Preparation Hub",
            keywords: "learning topics resources",
            target: "#preparation",
            type: "Dashboard section"
        },
        {
            label: "Progress Tracking",
            keywords: "progress activity completion",
            target: "#progress",
            type: "Dashboard section"
        },
        {
            label: "Settings",
            keywords: "account appearance theme logout",
            target: "#settings",
            type: "Dashboard section"
        }
    ];

    let activeResults = [];
    let activeResultIndex = 0;
    let authenticatedProfile = null;
    let activities = [];
    let readActivityIds = new Set();
    let pendingActivities = [];

    function setExpanded(element, expanded) {
        if (element) {
            element.setAttribute("aria-expanded", String(expanded));
        }
    }

    function closePopovers() {
        if (profileMenu) {
            profileMenu.hidden = true;
        }
        if (notificationPanel) {
            notificationPanel.hidden = true;
        }
        profileTriggers.forEach((trigger) => setExpanded(trigger, false));
        setExpanded(notificationButton, false);
    }

    function navigateTo(target) {
        closePopovers();
        if (searchDialog && searchDialog.open) {
            searchDialog.close();
        }
        if (target === "interview.html") {
            window.location.href = target;
            return;
        }

        const destination = document.querySelector(target);
        if (!destination) {
            return;
        }
        const navTarget = target === "#settings-account"
            ? "#settings"
            : target;
        document.querySelectorAll(".sidebar__nav .nav-item").forEach((item) => {
            const active = item.getAttribute("href") === navTarget;
            item.classList.toggle("nav-item--active", active);
            if (active) {
                item.setAttribute("aria-current", "page");
            } else {
                item.removeAttribute("aria-current");
            }
        });
        destination.scrollIntoView({
            behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches
                ? "auto"
                : "smooth",
            block: "start"
        });
        if (window.location.hash !== target) {
            window.history.replaceState(null, "", target);
        }
    }

    function renderSearchResults(query) {
        if (!searchResults) {
            return;
        }
        const normalizedQuery = query.trim().toLowerCase();
        activeResults = destinations.filter((item) => {
            const searchable = `${item.label} ${item.keywords}`.toLowerCase();
            return !normalizedQuery || searchable.includes(normalizedQuery);
        });
        activeResultIndex = 0;
        searchResults.replaceChildren();

        activeResults.forEach((item, index) => {
            const button = document.createElement("button");
            button.type = "button";
            button.className = "dashboard-search-result";
            button.setAttribute("role", "option");
            button.setAttribute("aria-selected", String(index === 0));
            const label = document.createElement("span");
            label.textContent = item.label;
            const type = document.createElement("small");
            type.textContent = item.type;
            button.append(label, type);
            button.addEventListener("click", () => navigateTo(item.target));
            searchResults.append(button);
        });

        if (searchEmpty) {
            searchEmpty.hidden = activeResults.length > 0;
        }
    }

    function updateActiveSearchResult() {
        const results = searchResults
            ? Array.from(searchResults.querySelectorAll(".dashboard-search-result"))
            : [];
        results.forEach((result, index) => {
            const active = index === activeResultIndex;
            result.classList.toggle("is-active", active);
            result.setAttribute("aria-selected", String(active));
        });
    }

    if (searchButton && searchDialog) {
        searchButton.addEventListener("click", () => {
            closePopovers();
            renderSearchResults("");
            if (typeof searchDialog.showModal === "function") {
                searchDialog.showModal();
            } else {
                searchDialog.setAttribute("open", "");
            }
            if (searchInput) {
                searchInput.value = "";
                searchInput.focus();
            }
        });
    }

    if (closeSearchButton && searchDialog) {
        closeSearchButton.addEventListener("click", () => searchDialog.close());
    }

    if (searchDialog) {
        searchDialog.addEventListener("click", (event) => {
            if (event.target === searchDialog) {
                searchDialog.close();
            }
        });
        searchDialog.addEventListener("close", () => {
            if (searchButton) {
                searchButton.focus();
            }
        });
    }

    if (searchInput) {
        searchInput.addEventListener("input", () => {
            renderSearchResults(searchInput.value);
        });
        searchInput.addEventListener("keydown", (event) => {
            if (!activeResults.length) {
                return;
            }
            if (event.key === "ArrowDown" || event.key === "ArrowUp") {
                event.preventDefault();
                const direction = event.key === "ArrowDown" ? 1 : -1;
                activeResultIndex =
                    (activeResultIndex + direction + activeResults.length)
                    % activeResults.length;
                updateActiveSearchResult();
            } else if (event.key === "Enter") {
                event.preventDefault();
                navigateTo(activeResults[activeResultIndex].target);
            }
        });
    }

    function toggleProfileMenu(trigger) {
        if (!profileMenu) {
            return;
        }
        const shouldOpen = profileMenu.hidden;
        closePopovers();
        profileMenu.hidden = !shouldOpen;
        profileTriggers.forEach((item) =>
            setExpanded(item, shouldOpen && item === trigger)
        );
    }

    profileTriggers.forEach((trigger) => {
        trigger.addEventListener("click", () => toggleProfileMenu(trigger));
    });

    if (notificationButton && notificationPanel) {
        notificationButton.addEventListener("click", () => {
            const shouldOpen = notificationPanel.hidden;
            closePopovers();
            notificationPanel.hidden = !shouldOpen;
            setExpanded(notificationButton, shouldOpen);
        });
    }

    document.querySelectorAll("[data-close-popover]").forEach((button) => {
        button.addEventListener("click", closePopovers);
    });

    document.querySelectorAll("[data-profile-navigation]").forEach((link) => {
        link.addEventListener("click", (event) => {
            event.preventDefault();
            navigateTo(link.getAttribute("href"));
        });
    });

    document.addEventListener("click", (event) => {
        const target = event.target;
        const insideControl = profileMenu?.contains(target)
            || notificationPanel?.contains(target)
            || profileTriggers.some((trigger) => trigger.contains(target))
            || notificationButton?.contains(target);
        if (!insideControl) {
            closePopovers();
        }
    });

    document.addEventListener("keydown", (event) => {
        if (event.key === "Escape") {
            closePopovers();
        }
    });

    function activityKey(activity) {
        const source = [
            activity.type || "",
            activity.title || "",
            activity.detail || "",
            activity.occurredAt || ""
        ].join("|");
        let hash = 2166136261;
        for (let index = 0; index < source.length; index += 1) {
            hash ^= source.charCodeAt(index);
            hash = Math.imul(hash, 16777619);
        }
        return (hash >>> 0).toString(16);
    }

    function notificationStorageKey() {
        return authenticatedProfile
            ? `hirepilot-notifications-read:${authenticatedProfile.userId}`
            : null;
    }

    function persistReadActivityIds() {
        const key = notificationStorageKey();
        if (!key) {
            return;
        }
        try {
            localStorage.setItem(key, JSON.stringify(Array.from(readActivityIds)));
        } catch (error) {
            console.warn("Could not persist notification read status.", error);
        }
    }

    function formatActivityDate(value) {
        if (!value) {
            return "";
        }
        const date = new Date(value);
        return Number.isNaN(date.getTime())
            ? ""
            : date.toLocaleString();
    }

    function makeActivityCard(activity, unread) {
        const article = document.createElement("article");
        article.className = unread
            ? "notification-item notification-item--unread"
            : "notification-item";

        const title = document.createElement("h4");
        title.className = "notification-item__title";
        title.textContent = activity.title;
        article.append(title);

        if (unread) {
            const markRead = document.createElement("button");
            markRead.type = "button";
            markRead.className = "notification-item__mark";
            markRead.textContent = "Mark as read";
            markRead.addEventListener("click", (event) => {
                event.stopPropagation();
                readActivityIds.add(activityKey(activity));
                persistReadActivityIds();
                renderNotifications(activities);
            });
            article.append(markRead);
        } else {
            const readLabel = document.createElement("span");
            readLabel.className = "notification-item__read-label";
            readLabel.textContent = "Read";
            article.append(readLabel);
        }

        if (activity.detail) {
            const detail = document.createElement("p");
            detail.className = "notification-item__detail";
            detail.textContent = activity.detail;
            article.append(detail);
        }

        const dateText = formatActivityDate(activity.occurredAt);
        if (dateText) {
            const date = document.createElement("time");
            date.className = "notification-item__date";
            date.dateTime = activity.occurredAt;
            date.textContent = dateText;
            article.append(date);
        }
        return article;
    }

    function renderNotifications(sourceActivities) {
        activities = Array.isArray(sourceActivities)
            ? sourceActivities.filter((activity) =>
                activity && typeof activity.title === "string"
                && activity.title.trim()
            )
            : [];
        if (!unreadNotifications || !readNotifications) {
            return;
        }
        unreadNotifications.replaceChildren();
        readNotifications.replaceChildren();

        const unread = activities.filter((activity) =>
            !readActivityIds.has(activityKey(activity))
        );
        const read = activities.filter((activity) =>
            readActivityIds.has(activityKey(activity))
        );
        unread.forEach((activity) =>
            unreadNotifications.append(makeActivityCard(activity, true))
        );
        read.forEach((activity) =>
            readNotifications.append(makeActivityCard(activity, false))
        );

        if (notificationIndicator) {
            notificationIndicator.hidden = unread.length === 0;
        }
        if (notificationButton) {
            notificationButton.setAttribute(
                "aria-label",
                unread.length
                    ? `Notifications, ${unread.length} unread`
                    : "Notifications"
            );
        }
        if (markAllReadButton) {
            markAllReadButton.hidden = unread.length === 0;
        }
        if (notificationEmpty) {
            notificationEmpty.hidden = activities.length > 0;
        }
    }

    window.addEventListener("hirepilot:recent-activities", (event) => {
        pendingActivities = Array.isArray(event.detail) ? event.detail : [];
        if (authenticatedProfile) {
            renderNotifications(pendingActivities);
        }
    });

    if (markAllReadButton) {
        markAllReadButton.addEventListener("click", () => {
            activities.forEach((activity) =>
                readActivityIds.add(activityKey(activity))
            );
            persistReadActivityIds();
            renderNotifications(activities);
        });
    }

    function setProfile(profile) {
        const fullName = profile && profile.fullName
            ? String(profile.fullName).trim()
            : "";
        const email = profile && profile.email
            ? String(profile.email).trim()
            : "";
        const firstName = fullName ? fullName.split(/\s+/)[0] : "";
        const initials = fullName
            ? fullName.split(/\s+/).slice(0, 2)
                .map((part) => part.charAt(0).toUpperCase()).join("")
            : "?";
        const displayName = fullName || "Name unavailable";
        const nameElements = [
            document.getElementById("sidebarUserName"),
            document.getElementById("profileMenuName"),
            document.getElementById("settingsAccountName")
        ];
        nameElements.forEach((element) => {
            if (element) {
                element.textContent = displayName;
            }
        });
        const emailElements = [
            document.getElementById("profileMenuEmail"),
            document.getElementById("settingsAccountEmail")
        ];
        emailElements.forEach((element) => {
            if (element) {
                element.textContent = email || "Email unavailable";
            }
        });
        const heroName = document.getElementById("heroUserName");
        if (heroName) {
            heroName.textContent = firstName ? `${firstName}.` : "User.";
        }
        ["headerAvatar", "sidebarAvatar"].forEach((id) => {
            const avatar = document.getElementById(id);
            if (avatar) {
                avatar.textContent = initials;
                avatar.title = fullName || "Profile";
                avatar.setAttribute(
                    "aria-label",
                    fullName ? `Open profile menu for ${fullName}` : "Open profile menu"
                );
            }
        });
        const sidebarButton = document.getElementById("sidebarProfileButton");
        if (sidebarButton) {
            sidebarButton.setAttribute(
                "aria-label",
                fullName ? `Open profile menu for ${fullName}` : "Open profile menu"
            );
        }
    }

    function clearFrontendAuthState() {
        let userId = null;
        try {
            const cached = JSON.parse(
                sessionStorage.getItem("hirepilotUser") || "null"
            );
            userId = cached && cached.userId ? String(cached.userId) : null;
        } catch (error) {
            console.warn("Could not read the cached account during sign-out.", error);
        }

        sessionStorage.removeItem("hirepilotUser");
        sessionStorage.removeItem("hirepilotResumeUploadState");
        sessionStorage.removeItem("hirepilotResumeAnalysis");
        if (userId) {
            const interviewPrefix = `hirepilotInterview:${userId}:`;
            for (let index = sessionStorage.length - 1; index >= 0; index -= 1) {
                const key = sessionStorage.key(index);
                if (key && key.startsWith(interviewPrefix)) {
                    sessionStorage.removeItem(key);
                }
            }
        }
    }

    function setLogoutError(message) {
        [logoutError, settingsLogoutError].forEach((element) => {
            if (element) {
                element.textContent = message;
                element.hidden = !message;
            }
        });
    }

    async function logout() {
        setLogoutError("");
        logoutButtons.forEach((button) => {
            button.disabled = true;
            button.setAttribute("aria-busy", "true");
        });
        try {
            const response = await fetch(`${API_BASE_URL}/api/auth/logout`, {
                method: "POST",
                credentials: "include"
            });
            if (!response.ok) {
                throw new Error(`Sign-out failed (${response.status}).`);
            }
            clearFrontendAuthState();
            window.location.replace("login.html");
        } catch (error) {
            console.error("Could not sign out.", error);
            setLogoutError(error.message || "Could not log out. Please try again.");
            logoutButtons.forEach((button) => {
                button.disabled = false;
                button.removeAttribute("aria-busy");
            });
        }
    }

    logoutButtons.forEach((button) => {
        button.addEventListener("click", logout);
    });

    function setProfileLoadError() {
        setProfile(null);
        const menuError = document.getElementById("profileMenuError");
        if (menuError) {
            menuError.textContent = "Account details could not be verified.";
            menuError.hidden = false;
        }
    }

    async function loadAuthenticatedProfile() {
        try {
            const response = await fetch(`${API_BASE_URL}/api/auth/me`, {
                credentials: "include"
            });
            if (response.status === 401) {
                clearFrontendAuthState();
                window.location.replace("login.html");
                return;
            }
            const result = await response.json();
            if (!response.ok) {
                throw new Error(
                    result.message || result.error
                    || `Profile lookup failed (${response.status}).`
                );
            }
            if (!result.userId) {
                throw new Error("The authenticated profile response was incomplete.");
            }

            authenticatedProfile = {
                userId: result.userId,
                fullName: result.fullName,
                email: result.email
            };
            setProfile(authenticatedProfile);
            try {
                const cachedValue = JSON.parse(
                    sessionStorage.getItem("hirepilotUser") || "{}"
                );
                const cached = cachedValue
                    && typeof cachedValue === "object"
                    && !Array.isArray(cachedValue)
                    ? cachedValue
                    : {};
                sessionStorage.setItem("hirepilotUser", JSON.stringify({
                    ...cached,
                    ...authenticatedProfile
                }));
            } catch (error) {
                console.warn("Could not refresh the cached profile.", error);
            }

            const storageKey = notificationStorageKey();
            try {
                const storedReadIds = JSON.parse(
                    localStorage.getItem(storageKey) || "[]"
                );
                readActivityIds = new Set(
                    Array.isArray(storedReadIds) ? storedReadIds : []
                );
            } catch (error) {
                console.warn("Could not read notification status.", error);
                readActivityIds = new Set();
            }
            renderNotifications(pendingActivities);
        } catch (error) {
            console.error("Could not verify the authenticated profile.", error);
            setProfileLoadError();
        }
    }

    const themeValue = document.getElementById("settingsThemeValue");
    function updateSettingsThemeLabel() {
        if (themeValue) {
            const theme = document.documentElement.getAttribute("data-theme");
            themeValue.textContent = theme === "light" ? "Light" : "Dark";
        }
    }
    updateSettingsThemeLabel();
    if (themeValue && typeof MutationObserver !== "undefined") {
        const themeObserver = new MutationObserver(updateSettingsThemeLabel);
        themeObserver.observe(document.documentElement, {
            attributes: true,
            attributeFilter: ["data-theme"]
        });
    }

    const settingsThemeFocus = document.getElementById("settingsThemeFocus");
    if (settingsThemeFocus) {
        settingsThemeFocus.addEventListener("click", () => {
            const themeToggle = document.getElementById("themeToggle");
            if (themeToggle) {
                themeToggle.focus();
                themeToggle.scrollIntoView({ behavior: "smooth", block: "center" });
            }
        });
    }

    document.addEventListener("DOMContentLoaded", () => {
        renderSearchResults("");
        setProfile(null);
        loadAuthenticatedProfile();
    });
})();