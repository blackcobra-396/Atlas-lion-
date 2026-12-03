import { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.aistudio.atlaslion.app',
  appName: 'ATLAS LION',
  webDir: 'web/dist',
  server: {
    androidScheme: 'https'
  },
  plugins: {
    SplashScreen: {
      launchShowDuration: 1500,
      backgroundColor: "#08080B",
      showSpinner: false
    }
  }
};

export default config;
