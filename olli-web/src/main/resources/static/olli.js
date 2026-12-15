// On narrow screens two columns fit. After each selection, slide to the pair that shows it.
(() => {
  const slide = (behavior) => {
    const columns = document.getElementById("columns");
    const path = document.getElementById("path");
    if (columns && path && columns.scrollWidth > columns.clientWidth) {
      const target = columns.children[Number(path.dataset.slide)];
      columns.scrollTo({ left: target.offsetLeft - columns.offsetLeft, behavior });
    }
  };
  document.addEventListener("htmx:oobAfterSwap", (event) => {
    if (event.detail.target.id === "path") {
      const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
      slide(calm ? "instant" : "smooth");
    }
  });
  // Runs at once on a full load, and again when htmx restores a page from history.
  slide("instant");
  document.addEventListener("htmx:historyRestore", () => slide("instant"));
})();
