const authApiBase =
    `${window.location.protocol}//${window.location.hostname}:8081`;

const forgotPasswordForm = document.getElementById("forgotPasswordForm");
if (forgotPasswordForm) {
    const status = document.getElementById("recoveryStatus");
    const submit = document.getElementById("recoverySubmit");

    forgotPasswordForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        status.textContent = "";
        status.className = "auth-status";
        submit.disabled = true;

        try {
            const response = await fetch(
                `${authApiBase}/api/auth/password-reset/request`,
                {
                    method: "POST",
                    credentials: "include",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        email: document.getElementById("recoveryEmail").value.trim()
                    })
                }
            );

            if (!response.ok) {
                throw new Error("Request failed.");
            }

            const result = await response.json();
            status.textContent = result.message;
            status.classList.add("auth-status--success");
        } catch (error) {
            status.textContent =
                "We couldn’t submit the request right now. Please try again later.";
            status.classList.add("auth-status--error");
        } finally {
            submit.disabled = false;
        }
    });
}

const resetPasswordForm = document.getElementById("resetPasswordForm");
if (resetPasswordForm) {
    const status = document.getElementById("resetStatus");
    const submit = document.getElementById("resetSubmit");
    const token = new URLSearchParams(window.location.search).get("token");

    if (!token) {
        status.textContent =
            "This password reset link is invalid or has expired. Request a new link to continue.";
        status.classList.add("auth-status--error");
        resetPasswordForm.hidden = true;
    }

    resetPasswordForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        status.textContent = "";
        status.className = "auth-status";

        const newPassword = document.getElementById("newPassword").value;
        const confirmPassword = document.getElementById("confirmPassword").value;
        if (newPassword !== confirmPassword) {
            status.textContent = "The passwords do not match.";
            status.classList.add("auth-status--error");
            return;
        }

        submit.disabled = true;
        try {
            const response = await fetch(
                `${authApiBase}/api/auth/password-reset/confirm`,
                {
                    method: "POST",
                    credentials: "include",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        token,
                        newPassword,
                        confirmPassword
                    })
                }
            );

            if (!response.ok) {
                throw new Error("Password reset failed.");
            }

            const result = await response.json();
            status.textContent = result.message;
            status.classList.add("auth-status--success");
            resetPasswordForm.hidden = true;
        } catch (error) {
            status.textContent =
                "We couldn’t reset the password. The link may be invalid or expired, or the password may not meet the requirements.";
            status.classList.add("auth-status--error");
        } finally {
            submit.disabled = false;
        }
    });
}
