/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,vue}"],
  theme: {
    extend: {
      colors: {
        primary: "var(--vt-color-primary)",
        surface: "var(--vt-color-surface)",
        border: "var(--vt-color-border)",
      },
    },
  },
  plugins: [],
};
