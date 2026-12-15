# 0030. The URL holds the view

**Status:** default, awaiting review

## Decision
- The URL lists selections in the order they were made, plus the search texts: `/?select=code:shop.Billing&select=spec:INV-012&specs=paid`.
- Each column is filtered by the selections made before its own. The starting column therefore stays complete. Choosing another item in a column drops the selections made after it, and choosing the same item again deselects it.
- If exactly one item is linked, its detail opens without a click.
- HTMX replaces only the lists and details. Search fields, scroll positions and the drawer stay in place. Without JavaScript, links and search still work as full page loads.
- Loading or reloading the page reads the project again. Clicks and searches use what was last read. The back button also loads a full page.

## Why
Filtering every column by every selection would leave each list with only the item already chosen. Order solves that, and works like a Finder column view in any direction.

## Consequences
- HTMX 2 comes from a WebJar inside the jar, so the UI works offline. Version 4 exists but changes behaviour; moving is a separate decision.
- The HTMX behaviour was checked by hand in headless Chromium. Automated tests cover the endpoints and that the page swaps exactly the parts the server sends, not the browser itself.
