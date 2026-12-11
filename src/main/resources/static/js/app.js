// Asks for confirmation before submitting any form that has a data-confirm attribute,
// e.g. <form data-confirm="Delete this table?">.
// Kept in an external file (not inline onclick="...") so the Content Security Policy
// can block all inline scripts.
document.addEventListener('submit', function (event) {
    const message = event.target.getAttribute('data-confirm');
    if (message && !window.confirm(message)) {
        event.preventDefault();
    }
});
