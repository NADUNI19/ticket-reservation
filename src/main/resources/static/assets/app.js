
const API = "/api";

const state = {
    token: localStorage.getItem("ticketToken"),
    user: null,
    role: null,
    events: [],
    reservations: [],
    users: [],
    currentPage: "dashboard",
    editingEvent: false
};

const $ = id => document.getElementById(id);

function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[char]);
}

function money(value) {
    return "LKR " + Number(value || 0).toLocaleString("en-US", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
}

function formatDate(value) {
    if (!value) return "Not available";
    const date = new Date(value);
    return Number.isNaN(date.getTime())
        ? value
        : date.toLocaleString();
}

function showToast(message, type = "success") {
    const toast = $("toast");
    toast.textContent = message;
    toast.className = `toast ${type}`;
    setTimeout(() => toast.classList.add("hidden"), 3500);
}

function setMessage(id, message, success = false) {
    const element = $(id);
    if (!element) return;
    element.textContent = message;
    element.className = success ? "message success" : "message error";
}

function authHeaders() {
    return {
        "Content-Type": "application/json",
        ...(state.token
            ? { Authorization: `Bearer ${state.token}` }
            : {})
    };
}

async function api(path, options = {}) {
    const response = await fetch(API + path, {
        ...options,
        headers: {
            ...authHeaders(),
            ...(options.headers || {})
        }
    });

    if (response.status === 204) return null;

    const text = await response.text();
    let data = null;

    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = text;
    }

    if (!response.ok) {
        const message = data?.message ||
            data?.error ||
            (typeof data === "string" ? data : null) ||
            `Request failed (${response.status})`;
        throw new Error(message);
    }

    return data;
}

function showAuth(tab = "login") {
    $("authPage").classList.remove("hidden");
    $("appPage").classList.add("hidden");

    $("loginForm").classList.toggle("hidden", tab !== "login");
    $("registerForm").classList.toggle("hidden", tab !== "register");

    $("loginTab").classList.toggle("active", tab === "login");
    $("registerTab").classList.toggle("active", tab === "register");
}

function showApplication() {
    $("authPage").classList.add("hidden");
    $("appPage").classList.remove("hidden");

    const name = state.user?.fullName || state.user?.username || "User";
    $("sidebarName").textContent = name;
    $("sidebarRole").textContent = state.role;
    $("userAvatar").textContent = name.charAt(0).toUpperCase();
    $("topbarUser").textContent = name;

    buildNavigation();
    navigate("dashboard");
}

function buildNavigation() {
    const menus = {
        ADMIN: [
            ["dashboard", "▦", "Dashboard"],
            ["events", "▣", "Manage Events"],
            ["reservations", "▤", "All Reservations"],
            ["users", "♙", "Manage Users"]
        ],
        ORGANIZER: [
            ["dashboard", "▦", "Dashboard"],
            ["events", "▣", "My Events"],
            ["reservations", "▤", "Reservations"]
        ],
        CUSTOMER: [
            ["dashboard", "▦", "Dashboard"],
            ["events", "▣", "Browse Events"],
            ["myReservations", "▤", "My Reservations"]
        ]
    };

    $("sidebarNav").innerHTML = (menus[state.role] || [])
        .map(([page, icon, label]) => `
            <button class="nav-item" data-page="${page}">
                <span>${icon}</span>${label}
            </button>
        `).join("");

    $("sidebarNav").querySelectorAll("[data-page]").forEach(button => {
        button.addEventListener("click", () => navigate(button.dataset.page));
    });
}

async function navigate(page) {
    state.currentPage = page;

    document.querySelectorAll(".nav-item").forEach(button => {
        button.classList.toggle("active", button.dataset.page === page);
    });

    const titles = {
        dashboard: ["Dashboard", "Overview of your account"],
        events: ["Events", "Discover and manage events"],
        reservations: ["Reservations", "View reservation records"],
        myReservations: ["My Reservations", "Manage your bookings"],
        users: ["Manage Users", "Manage system users"]
    };

    $("pageTitle").textContent = titles[page]?.[0] || "Dashboard";
    $("pageSubtitle").textContent = titles[page]?.[1] || "";

    $("content").innerHTML = '<div class="loading">Loading...</div>';

    try {
        if (page === "dashboard") await renderDashboard();
        if (page === "events") await renderEventsPage();
        if (page === "myReservations") await renderMyReservations();
        if (page === "reservations") await renderAllReservations();
        if (page === "users") await renderUsers();
    } catch (error) {
        $("content").innerHTML = `
            <div class="empty-state">
                <h3>Unable to load this page</h3>
                <p>${escapeHTML(error.message)}</p>
            </div>`;
    }
}

/* AUTHENTICATION */
/* DEMO ACCOUNTS */

const demoAccounts = {
    admin: {
        username: "admin",
        password: "admin123"
    },
    organizer: {
        username: "organizer",
        password: "organizer123"
    },
    customer: {
        username: "customer",
        password: "customer123"
    }
};

document.querySelectorAll("[data-demo]").forEach(button => {
    button.addEventListener("click", () => {
        const account = demoAccounts[button.dataset.demo];

        if (!account) return;

        $("loginUsername").value = account.username;
        $("loginPassword").value = account.password;

        setMessage("loginMessage", "Demo account details filled successfully.", true);
    });
});

$("loginTab").addEventListener("click", () => showAuth("login"));
$("registerTab").addEventListener("click", () => showAuth("register"));

$("loginForm").addEventListener("submit", async event => {
    event.preventDefault();
    setMessage("loginMessage", "");

    try {
        const result = await api("/auth/login", {
            method: "POST",
            body: JSON.stringify({
                username: $("loginUsername").value.trim(),
                password: $("loginPassword").value
            })
        });

        state.token = result.token;
        state.user = result.user;
        state.role = String(result.role || result.user?.role || "")
            .replace("ROLE_", "").toUpperCase();

        localStorage.setItem("ticketToken", result.token);
        showApplication();
        showToast("Login successful!");
    } catch (error) {
        setMessage("loginMessage", error.message);
    }
});

$("registerForm").addEventListener("submit", async event => {
    event.preventDefault();
    setMessage("registerMessage", "");

    const registeredUsername = $("registerUsername").value.trim();

    try {
        await api("/auth/register", {
            method: "POST",
            body: JSON.stringify({
                fullName: $("registerFullName").value.trim(),
                username: registeredUsername,
                password: $("registerPassword").value
            })
        });

        $("registerForm").reset();
        $("loginUsername").value = registeredUsername;
        showAuth("login");
        setMessage("loginMessage",
            "Registration successful. Please login.", true);
    } catch (error) {
        setMessage("registerMessage", error.message);
    }
});

$("logoutBtn").addEventListener("click", () => {
    localStorage.removeItem("ticketToken");
    state.token = null;
    state.user = null;
    state.role = null;
    showAuth("login");
    showToast("You have logged out.");
});

/* DASHBOARD */

async function renderDashboard() {
    const role = state.role;

    if (role === "ADMIN") {
        const [users, events, stats] = await Promise.all([
            api("/admin/users"),
            api("/events"),
            api("/admin/stats")
        ]);

        state.users = users || [];
        state.events = events || [];

        $("content").innerHTML = `
            <section class="welcome-card">
                <div>
                    <p class="eyebrow">ADMINISTRATOR PANEL</p>
                    <h2>Welcome, ${escapeHTML(state.user.fullName)}!</h2>
                    <p>Manage users, events and reservations from one place.</p>
                </div>
                <span class="welcome-icon">🛡️</span>
            </section>
            <section class="stats-grid">
                ${statCard("Total Users", stats.totalUsers ?? state.users.length, "♙")}
                ${statCard("Total Events", stats.totalEvents ?? state.events.length, "▣")}
                ${statCard("Total Reservations", stats.totalReservations ?? "—", "▤")}
                ${statCard("Confirmed Reservations", stats.confirmedReservations ?? "—", "✓")}
            </section>
            <section class="panel">
                <div class="section-heading">
                    <div><h3>Quick Actions</h3><p>Manage your system</p></div>
                </div>
                <div class="quick-actions">
                    <button class="action-card" data-go="users">♙<strong>Manage Users</strong></button>
                    <button class="action-card" data-go="events">▣<strong>Manage Events</strong></button>
                    <button class="action-card" data-go="reservations">▤<strong>Reservations</strong></button>
                </div>
            </section>`;
    }

    if (role === "ORGANIZER") {
        const events = await api("/events");
        state.events = (events || []).filter(event =>
            event.organizerUsername === state.user.username
        );

        $("content").innerHTML = `
            <section class="welcome-card organizer">
                <div>
                    <p class="eyebrow">ORGANIZER PANEL</p>
                    <h2>Welcome, ${escapeHTML(state.user.fullName)}!</h2>
                    <p>Create and manage your own events.</p>
                </div>
                <span class="welcome-icon">🎤</span>
            </section>
            <section class="stats-grid">
                ${statCard("My Events", state.events.length, "▣")}
                ${statCard("Total Seats", state.events.reduce((n, e) => n + Number(e.totalSeats || 0), 0), "♙")}
                ${statCard("Available Seats", state.events.reduce((n, e) => n + Number(e.availableSeats || 0), 0), "✓")}
            </section>
            <section class="panel">
                <div class="section-heading">
                    <div><h3>My Events</h3><p>Your created events</p></div>
                    <button class="primary-btn" id="dashboardCreateEvent">+ Create Event</button>
                </div>
                ${eventCards(state.events, true)}
            </section>`;
        $("dashboardCreateEvent").addEventListener("click", () => openEventModal());
    }

    if (role === "CUSTOMER") {
        const [events, reservations] = await Promise.all([
            api("/events"),
            api("/reservations/my")
        ]);

        state.events = events || [];
        state.reservations = reservations || [];

        const confirmed = state.reservations.filter(r => r.status === "CONFIRMED");

        $("content").innerHTML = `
            <section class="welcome-card customer">
                <div>
                    <p class="eyebrow">CUSTOMER PANEL</p>
                    <h2>Hello, ${escapeHTML(state.user.fullName)}!</h2>
                    <p>Find your next experience and reserve your tickets.</p>
                </div>
                <span class="welcome-icon">🎟️</span>
            </section>
            <section class="stats-grid">
                ${statCard("Available Events", state.events.length, "▣")}
                ${statCard("My Reservations", state.reservations.length, "▤")}
                ${statCard("Confirmed Bookings", confirmed.length, "✓")}
            </section>
            <section class="panel">
                <div class="section-heading">
                    <div><h3>Upcoming Events</h3><p>Explore available events</p></div>
                    <button class="outline-btn" data-go="events">View All Events →</button>
                </div>
                ${eventCards(state.events.slice(0, 3), false)}
            </section>`;
    }

    wireNavigationButtons();
}

function statCard(label, value, icon) {
    return `
        <div class="stat-card">
            <div class="stat-icon">${icon}</div>
            <p>${escapeHTML(label)}</p>
            <h2>${escapeHTML(value)}</h2>
        </div>`;
}

function wireNavigationButtons() {
    document.querySelectorAll("[data-go]").forEach(button => {
        button.addEventListener("click", () => navigate(button.dataset.go));
    });
}

/* EVENTS */

async function renderEventsPage() {
    const events = await api("/events");
    state.events = events || [];

    let visible = state.events;

    if (state.role === "ORGANIZER") {
        visible = visible.filter(event =>
            event.organizerUsername === state.user.username
        );
    }

    const canManage = state.role === "ADMIN" || state.role === "ORGANIZER";
    const canDelete = state.role === "ADMIN";

    $("content").innerHTML = `
        <section class="panel">
            <div class="section-heading">
                <div><h3>${state.role === "CUSTOMER" ? "Discover Events" : "Event Management"}</h3>
                <p>${state.role === "CUSTOMER" ? "Find an event and reserve your seats." : "Create and manage events."}</p></div>
                ${canManage ? '<button class="primary-btn" id="createEventBtn">+ Create Event</button>' : ""}
            </div>
            <div class="search-row">
                <input id="eventSearch" type="search" placeholder="Search events by name or venue...">
                <button class="outline-btn" id="searchEventBtn">Search</button>
            </div>
            <div id="eventList">${eventCards(visible, canManage, canDelete)}</div>
        </section>`;

    if (canManage) {
        $("createEventBtn").addEventListener("click", () => openEventModal());
    }

    $("searchEventBtn").addEventListener("click", () => {
        const term = $("eventSearch").value.toLowerCase().trim();
        const filtered = visible.filter(e =>
            `${e.name} ${e.venue}`.toLowerCase().includes(term)
        );
        $("eventList").innerHTML = eventCards(filtered, canManage, canDelete);
        wireEventButtons();
    });

    $("eventSearch").addEventListener("input", () => {
        const term = $("eventSearch").value.toLowerCase().trim();
        const filtered = visible.filter(e =>
            `${e.name} ${e.venue}`.toLowerCase().includes(term)
        );
        $("eventList").innerHTML = eventCards(filtered, canManage, canDelete);
        wireEventButtons();
    });

    wireEventButtons();
}

function eventCards(events, canManage, canDelete = false) {
    if (!events.length) {
        return `<div class="empty-state"><h3>No events found</h3><p>There are no events to display.</p></div>`;
    }

    return `<div class="event-grid">${events.map(event => `
        <article class="event-card">
            <div class="event-cover">
                <span>🎵</span>
                <span class="event-status">${Number(event.availableSeats) > 0 ? "Available" : "Sold Out"}</span>
            </div>
            <div class="event-info">
                <h3>${escapeHTML(event.name)}</h3>
                <p>📍 ${escapeHTML(event.venue)}</p>
                <p>📅 ${escapeHTML(formatDate(event.date))}</p>
                <p>🎟 ${escapeHTML(event.availableSeats)} / ${escapeHTML(event.totalSeats)} seats available</p>
                <div class="event-price">${money(event.ticketPrice)}</div>
                <div class="card-actions">
                    ${state.role === "CUSTOMER" && Number(event.availableSeats) > 0
                        ? `<button class="primary-btn" data-book="${escapeHTML(event.id)}">Book Tickets</button>` : ""}
                    ${canManage
                        ? `<button class="outline-btn" data-edit-event="${escapeHTML(event.id)}">Edit</button>` : ""}
                    ${canDelete
                        ? `<button class="danger-btn" data-delete-event="${escapeHTML(event.id)}">Delete</button>` : ""}
                </div>
            </div>
        </article>
    `).join("")}</div>`;
}

function wireEventButtons() {
    document.querySelectorAll("[data-book]").forEach(button => {
        button.addEventListener("click", () => openBookingModal(button.dataset.book));
    });

    document.querySelectorAll("[data-edit-event]").forEach(button => {
        button.addEventListener("click", () => {
            const event = state.events.find(e => e.id === button.dataset.editEvent);
            if (event) openEventModal(event);
        });
    });

    document.querySelectorAll("[data-delete-event]").forEach(button => {
        button.addEventListener("click", async () => {
            if (!confirm("Are you sure you want to delete this event?")) return;
            try {
                await api(`/events/${encodeURIComponent(button.dataset.deleteEvent)}`, {
                    method: "DELETE"
                });
                showToast("Event deleted successfully.");
                navigate(state.currentPage);
            } catch (error) {
                showToast(error.message, "error");
            }
        });
    });
}

/* EVENT CREATE / UPDATE */

function openEventModal(event = null) {
    state.editingEvent = Boolean(event);
    $("eventModalTitle").textContent = event ? "Update Event" : "Create Event";
    $("eventId").value = event?.id || "";
    $("eventName").value = event?.name || "";
    $("eventVenue").value = event?.venue || "";
    $("eventDate").value = event?.date ? String(event.date).slice(0, 16) : "";
    $("eventSeats").value = event?.totalSeats ?? "";
    $("eventPrice").value = event?.ticketPrice ?? "";
    setMessage("eventMessage", "");
    $("eventModal").classList.remove("hidden");
}

function closeEventModal() {
    $("eventModal").classList.add("hidden");
}

$("closeEventModal").addEventListener("click", closeEventModal);

$("eventForm").addEventListener("submit", async event => {
    event.preventDefault();

    const id = $("eventId").value;
    const request = {
        name: $("eventName").value.trim(),
        venue: $("eventVenue").value.trim(),
        date: $("eventDate").value,
        totalSeats: Number($("eventSeats").value),
        ticketPrice: Number($("eventPrice").value)
    };

    try {
        await api(id ? `/events/${encodeURIComponent(id)}` : "/events", {
            method: id ? "PUT" : "POST",
            body: JSON.stringify(request)
        });

        closeEventModal();
        showToast(id ? "Event updated successfully." : "Event created successfully.");
        await navigate(state.currentPage);
    } catch (error) {
        setMessage("eventMessage", error.message);
    }
});

/* CUSTOMER BOOKING */

function openBookingModal(eventId) {
    const event = state.events.find(e => e.id === eventId);
    if (!event) return;

    $("bookingEventId").value = eventId;
    $("bookingEventName").textContent = `${event.name} — ${money(event.ticketPrice)} per ticket`;
    $("bookingSeats").value = 1;
    $("bookingSeats").max = Math.min(10, event.availableSeats);
    setMessage("bookingMessage", "");
    $("bookingModal").classList.remove("hidden");
}

$("closeBookingModal").addEventListener("click", () => {
    $("bookingModal").classList.add("hidden");
});

$("bookingForm").addEventListener("submit", async event => {
    event.preventDefault();

    const seats = Number($("bookingSeats").value);
    if (!Number.isInteger(seats) || seats < 1 || seats > 10) {
        setMessage("bookingMessage", "Please select between 1 and 10 seats.");
        return;
    }

    try {
        await api("/reservations", {
            method: "POST",
            body: JSON.stringify({
                eventId: $("bookingEventId").value,
                seats
            })
        });

        $("bookingModal").classList.add("hidden");
        showToast("Reservation created successfully.");
        await navigate(state.currentPage);
    } catch (error) {
        setMessage("bookingMessage", error.message);
    }
});

/* CUSTOMER RESERVATIONS */

async function renderMyReservations() {
    const reservations = await api("/reservations/my");
    state.reservations = reservations || [];

    $("content").innerHTML = `
        <section class="panel">
            <div class="section-heading">
                <div><h3>My Reservations</h3><p>Your ticket booking history</p></div>
            </div>
            ${reservationTable(state.reservations, "customer")}
        </section>`;

    wireReservationButtons();
}

async function renderAllReservations() {
    const reservations = await api("/reservations");
    state.reservations = reservations || [];

    let visible = state.reservations;

    if (state.role === "ORGANIZER") {
        const events = await api("/events");
        const ownIds = (events || [])
            .filter(e => e.organizerUsername === state.user.username)
            .map(e => e.id);

        visible = visible.filter(r => ownIds.includes(r.eventId));
    }

    $("content").innerHTML = `
        <section class="panel">
            <div class="section-heading">
                <div><h3>${state.role === "ADMIN" ? "All Reservations" : "Event Reservations"}</h3>
                <p>${state.role === "ADMIN" ? "All customer booking records" : "Reservations for your events"}</p></div>
            </div>
            ${reservationTable(visible, state.role === "ADMIN" ? "admin" : "staff")}
        </section>`;

    wireReservationButtons();
}

function reservationTable(reservations, mode) {
    if (!reservations.length) {
        return `<div class="empty-state"><h3>No reservations found</h3><p>Reservations will appear here.</p></div>`;
    }

    return `
        <div class="table-wrap">
            <table>
                <thead>
                    <tr>
                        <th>Booking Code</th>
                        <th>Event</th>
                        ${mode !== "customer" ? "<th>Customer</th>" : ""}
                        <th>Seats</th>
                        <th>Amount</th>
                        <th>Status</th>
                        <th>Date</th>
                        ${mode !== "staff" ? "<th>Actions</th>" : ""}
                    </tr>
                </thead>
                <tbody>
                    ${reservations.map(r => `
                        <tr>
                            <td><strong>${escapeHTML(r.code)}</strong></td>
                            <td>${escapeHTML(r.eventName)}</td>
                            ${mode !== "customer" ? `<td>${escapeHTML(r.customerUsername || "—")}</td>` : ""}
                            <td>${escapeHTML(r.seats)}</td>
                            <td>${money(r.amount)}</td>
                            <td><span class="status ${String(r.status).toLowerCase()}">${escapeHTML(r.status)}</span></td>
                            <td>${escapeHTML(formatDate(r.createdAt))}</td>
                            ${mode !== "staff" ? `<td class="table-actions">
                                ${mode === "customer" && r.status === "CONFIRMED"
                                    ? `<button class="small-btn" data-update-reservation="${escapeHTML(r.id)}">Update</button>` : ""}
                                ${(mode === "customer" || mode === "admin") && r.status === "CONFIRMED"
                                    ? `<button class="small-btn danger-text" data-cancel-reservation="${escapeHTML(r.id)}">Cancel</button>` : ""}
                            </td>` : ""}
                        </tr>
                    `).join("")}
                </tbody>
            </table>
        </div>`;
}

function wireReservationButtons() {
    document.querySelectorAll("[data-update-reservation]").forEach(button => {
        button.addEventListener("click", async () => {
            const reservation = state.reservations.find(r => r.id === button.dataset.updateReservation);
            if (!reservation) return;

            const value = prompt("Enter the new number of seats (1–10):", reservation.seats);
            if (value === null) return;

            const seats = Number(value);
            if (!Number.isInteger(seats) || seats < 1 || seats > 10) {
                showToast("Please enter a number between 1 and 10.", "error");
                return;
            }

            try {
                await api(`/reservations/${encodeURIComponent(reservation.id)}`, {
                    method: "PUT",
                    body: JSON.stringify({ seats })
                });
                showToast("Reservation updated successfully.");
                navigate(state.currentPage);
            } catch (error) {
                showToast(error.message, "error");
            }
        });
    });

    document.querySelectorAll("[data-cancel-reservation]").forEach(button => {
        button.addEventListener("click", async () => {
            if (!confirm("Are you sure you want to cancel this reservation?")) return;

            try {
                await api(`/reservations/${encodeURIComponent(button.dataset.cancelReservation)}`, {
                    method: "DELETE"
                });
                showToast("Reservation cancelled successfully.");
                navigate(state.currentPage);
            } catch (error) {
                showToast(error.message, "error");
            }
        });
    });
}

/* ADMIN USER MANAGEMENT */

async function renderUsers() {
    const users = await api("/admin/users");
    state.users = users || [];

    $("content").innerHTML = `
        <section class="panel">
            <div class="section-heading">
                <div><h3>System Users</h3><p>View, update and delete users</p></div>
            </div>
            ${state.users.length ? `
                <div class="table-wrap">
                    <table>
                        <thead>
                            <tr><th>Full Name</th><th>Username</th><th>Role</th><th>Actions</th></tr>
                        </thead>
                        <tbody>
                            ${state.users.map(user => `
                                <tr>
                                    <td>${escapeHTML(user.fullName)}</td>
                                    <td>${escapeHTML(user.username)}</td>
                                    <td><span class="role-badge ${String(user.role).toLowerCase()}">${escapeHTML(user.role)}</span></td>
                                    <td class="table-actions">
                                        <button class="small-btn" data-edit-user="${escapeHTML(user.id)}">Edit</button>
                                        <button class="small-btn danger-text" data-delete-user="${escapeHTML(user.id)}">Delete</button>
                                    </td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>` : '<div class="empty-state">No users found.</div>'}
        </section>`;

    document.querySelectorAll("[data-edit-user]").forEach(button => {
        button.addEventListener("click", () => editUser(button.dataset.editUser));
    });

    document.querySelectorAll("[data-delete-user]").forEach(button => {
        button.addEventListener("click", () => deleteUser(button.dataset.deleteUser));
    });
}

async function editUser(id) {
    const user = state.users.find(u => u.id === id);
    if (!user) return;

    const fullName = prompt("Enter full name:", user.fullName);
    if (fullName === null) return;

    const role = prompt("Enter role (ADMIN, ORGANIZER, CUSTOMER):", user.role);
    if (role === null) return;

    const validRole = role.trim().toUpperCase();
    if (!["ADMIN", "ORGANIZER", "CUSTOMER"].includes(validRole)) {
        showToast("Invalid role.", "error");
        return;
    }

    try {
        await api(`/admin/users/${encodeURIComponent(id)}`, {
            method: "PUT",
            body: JSON.stringify({
                fullName: fullName.trim(),
                role: validRole
            })
        });
        showToast("User updated successfully.");
        await renderUsers();
    } catch (error) {
        showToast(error.message, "error");
    }
}

async function deleteUser(id) {
    const user = state.users.find(u => u.id === id);
    if (!user) return;

    if (!confirm(`Delete user ${user.username}?`)) return;

    try {
        await api(`/admin/users/${encodeURIComponent(id)}`, {
            method: "DELETE"
        });
        showToast("User deleted successfully.");
        await renderUsers();
    } catch (error) {
        showToast(error.message, "error");
    }
}

/* SESSION RESTORE */

async function restoreSession() {
    if (!state.token) {
        showAuth("login");
        return;
    }

    try {
        const user = await api("/auth/me");
        state.user = user;
        state.role = String(user.role || "").replace("ROLE_", "").toUpperCase();

        if (!["ADMIN", "ORGANIZER", "CUSTOMER"].includes(state.role)) {
            throw new Error("Invalid user role.");
        }

        showApplication();
    } catch (error) {
        localStorage.removeItem("ticketToken");
        state.token = null;
        showAuth("login");
    }
}

restoreSession();
