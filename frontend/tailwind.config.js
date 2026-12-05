/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        brand: {
          50:  '#f0f4ff',
          100: '#e0e9ff',
          500: '#3b6bff',
          600: '#2d55e0',
          700: '#1e3fbd',
          900: '#0d1f6b',
        },
      },
    },
  },
  plugins: [],
};
