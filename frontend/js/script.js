// ================================
// PASSWORD SHOW / HIDE
// ================================

try {
    if (localStorage.getItem("hirepilot-theme") === "light") {
        document.documentElement.setAttribute("data-theme", "light");
    }
} catch (error) {
    console.warn("Could not read the saved theme.");
}

const passwordToggles = document.querySelectorAll(".password-toggle");

passwordToggles.forEach((toggle) => {

    toggle.addEventListener("click", () => {

        const input = toggle.parentElement.querySelector("input");

        if (input.type === "password") {
            input.type = "text";
            toggle.setAttribute("aria-label", "Hide password");
        } else {
            input.type = "password";
            toggle.setAttribute("aria-label", "Show password");
        }

    });

});


// ================================
// LOGIN FORM
// ================================

const loginForm = document.getElementById("loginForm");

if (loginForm) {

    const loginError = document.getElementById("loginError");

    loginForm.addEventListener("submit", async (event) => {

        event.preventDefault();

        // Clear previous error
        if (loginError) {
            loginError.textContent = "";
            loginError.classList.remove("show");
        }

        const email = document.getElementById("email").value.trim();
        const password = document.getElementById("password").value;

        // Prepare login data
        const loginData = {
            email: email,
            password: password
        };

        try {

            const response = await fetch(
                `${window.location.protocol}//${window.location.hostname}:8081/api/auth/login`,
                {
                    method: "POST",
                    credentials: "include",

                    headers: {
                        "Content-Type": "application/json"
                    },

                    body: JSON.stringify(loginData)
                }
            );

            const result = await response.json();

            // ================================
            // LOGIN SUCCESS
            // ================================

            if (response.ok) {

                // Store logged-in user information
                sessionStorage.setItem(
                    "hirepilotUser",
                    JSON.stringify(result)
                );

                // Go to dashboard
                window.location.href = "dashboard.html";

            }

            // ================================
            // LOGIN FAILED
            // ================================

            else {

                if (loginError) {

                    loginError.textContent =
                        result.message ||
                        "Invalid email or password.";

                    loginError.classList.add("show");

                }

            }

        } catch (error) {

            console.error("Login error:", error);

            if (loginError) {

                loginError.textContent =
                    "Unable to connect to HirePilot AI server.";

                loginError.classList.add("show");

            }

        }

    });


    // Remove error when user starts typing
    const loginInputs = document.querySelectorAll(
        "#email, #password"
    );

    loginInputs.forEach((input) => {

        input.addEventListener("input", () => {

            if (loginError) {

                loginError.textContent = "";
                loginError.classList.remove("show");

            }

        });

    });

}


// ================================
// REGISTER FORM
// ================================

const registerForm = document.getElementById("registerForm");

if (registerForm) {

    registerForm.addEventListener("submit", async (event) => {

        event.preventDefault();

        const fullName =
            document.getElementById("fullName").value.trim();

        const email =
            document.getElementById("registerEmail").value.trim();

        const password =
            document.getElementById("registerPassword").value;

        const confirmPassword =
            document.getElementById("confirmPassword").value;

        const targetRole =
            document.getElementById("targetRole").value;

        const experienceLevel =
            document.getElementById("experience").value;


        // ================================
        // CHECK PASSWORDS
        // ================================

        if (password !== confirmPassword) {

            alert("Passwords do not match.");
            return;

        }


        // ================================
        // PREPARE DATA
        // ================================

        const userData = {

            fullName: fullName,
            email: email,
            password: password,
            targetRole: targetRole,
            experienceLevel: experienceLevel

        };


        try {

            const response = await fetch(
                `${window.location.protocol}//${window.location.hostname}:8081/api/auth/register`,
                {
                    method: "POST",

                    headers: {
                        "Content-Type": "application/json"
                    },

                    body: JSON.stringify(userData)
                }
            );


            const result = await response.json();


            // ================================
            // REGISTRATION SUCCESS
            // ================================
if (response.ok) {

    alert("Account created successfully! Please sign in.");

    // Move user to login page
    window.location.href = "login.html";

}
            // ================================
            // REGISTRATION FAILED
            // ================================

            else {

                alert(
                    result.message ||
                    "Registration failed."
                );

            }


        } catch (error) {

            console.error(
                "Registration error:",
                error
            );

            alert(
                "Unable to connect to HirePilot AI server. " +
                "Please make sure the backend is running."
            );

        }

    });

}