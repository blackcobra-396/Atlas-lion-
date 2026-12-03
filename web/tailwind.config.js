/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./web/index.html",
    "./web/src/**/*.{js,ts,jsx,tsx}",
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        atlas: {
          gold: '#D4AF37',
          'gold-light': '#F0D268',
          'gold-dark': '#A6851C',
          violet: '#8050A9',
          'violet-light': '#A875D6',
          'violet-dark': '#552A7D',
          black: '#08080B',
          surface: '#13121A',
          'surface-variant': '#1D1B28',
          border: '#2E2B3E'
        }
      }
    },
  },
  plugins: [],
}
