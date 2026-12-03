import React from 'react';
import { BrowserRouter, Link, useLocation } from 'react-router-dom';
import { AppRoutes } from './routes/AppRoutes.tsx';
import { Tv, Film, Video, Heart, Search, User, Download, Shield, Radio, Settings, Users } from 'lucide-react';

const WebHeader: React.FC = () => {
  const location = useLocation();
  const isAdmin = location.pathname.startsWith('/admin');
  const nowStr = new Date().toLocaleString('fr-FR', {
    hour: '2-digit',
    minute: '2-digit',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  });

  const navLinks = [
    { to: '/home', label: 'Accueil', icon: Tv },
    { to: '/live', label: 'TV en direct', icon: Tv },
    { to: '/movies', label: 'Films', icon: Film },
    { to: '/series', label: 'Séries', icon: Video },
    { to: '/favorites', label: 'Favoris', icon: Heart },
    { to: '/download', label: 'APK', icon: Download },
  ];

  return (
    <header className="sticky top-0 z-50 bg-[#0A0912]/95 backdrop-blur-md border-b border-[#282537]">
      <div className="max-w-7xl mx-auto px-3 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-3">
        {/* Brand Logo & Wordmark + Clock */}
        <div className="flex items-center space-x-4">
          <Link to="/home" className="flex items-center space-x-3 group atlas-focusable rounded-xl p-1">
            <div className="w-10 h-10 rounded-xl bg-[#08080B] border-2 border-[#D4AF37] flex items-center justify-center shadow-lg shadow-[#8050A9]/20 group-hover:border-[#E8CA65] transition-all">
              <span className="text-[#D4AF37] font-black text-base tracking-wider">AL</span>
            </div>
            <div>
              <span className="text-base sm:text-lg font-black tracking-widest text-[#D4AF37]">ATLAS LION</span>
              <span className="block text-[9px] uppercase tracking-[0.22em] text-[#A675D6] font-bold">PLAYER</span>
            </div>
          </Link>

          <span className="hidden lg:inline-block text-xs font-medium text-[#A8A5B0]">
            {nowStr}
          </span>
        </div>

        {/* Navigation Links */}
        <nav className="hidden md:flex items-center space-x-1">
          {navLinks.map((item) => {
            const isActive = location.pathname === item.to;
            return (
              <Link
                key={item.to}
                to={item.to}
                className={`px-3 py-2 rounded-lg text-xs font-bold transition-all atlas-focusable ${
                  isActive
                    ? 'text-white bg-gradient-to-r from-[#8050A9] to-[#4C276D] border border-[#D4AF37]/60'
                    : 'text-[#A8A5B0] hover:text-white hover:bg-[#1D1B28]/70'
                }`}
              >
                {item.label}
              </Link>
            );
          })}
        </nav>

        {/* Right Smarters-Style Action Bar */}
        <div className="flex items-center space-x-1.5 sm:space-x-2">
          <Link
            to="/search"
            className="px-3 py-1.5 rounded-full bg-[#13121A] border border-[#8050A9]/50 text-xs font-semibold text-white hover:border-[#D4AF37] flex items-center space-x-1.5 transition-all atlas-focusable"
            title="Recherche"
          >
            <Search className="w-3.5 h-3.5 text-[#D4AF37]" />
            <span className="hidden sm:inline">Recherche</span>
          </Link>

          <Link
            to="/live"
            className="hidden sm:flex w-9 h-9 rounded-full bg-[#13121A]/80 border border-transparent hover:border-[#8050A9]/60 items-center justify-center text-white/85 hover:text-[#D4AF37] transition-all atlas-focusable"
            title="TV en direct"
          >
            <Radio className="w-4 h-4" />
          </Link>

          <Link
            to="/settings"
            className="hidden sm:flex w-9 h-9 rounded-full bg-[#13121A]/80 border border-transparent hover:border-[#8050A9]/60 items-center justify-center text-white/85 hover:text-[#D4AF37] transition-all atlas-focusable"
            title="Paramètres"
          >
            <Settings className="w-4 h-4" />
          </Link>

          <Link
            to="/xtream"
            className="w-9 h-9 rounded-full bg-[#1D1B28] border border-[#D4AF37]/50 flex items-center justify-center text-[#D4AF37] hover:bg-[#D4AF37] hover:text-[#08080B] transition-all atlas-focusable"
            title="Connexion Xtream Codes"
          >
            <Users className="w-4 h-4" />
          </Link>

          <Link
            to="/profile"
            className="w-9 h-9 rounded-full bg-[#1D1B28] border border-[#282537] flex items-center justify-center text-[#A8A5B0] hover:text-[#D4AF37] hover:border-[#D4AF37] transition-all atlas-focusable"
            title="Profil abonné"
          >
            <User className="w-4 h-4" />
          </Link>

          <Link
            to={isAdmin ? '/home' : '/admin'}
            className={`px-3 py-1.5 rounded-full text-xs font-bold flex items-center space-x-1.5 transition-all border atlas-focusable ${
              isAdmin
                ? 'bg-[#8050A9] text-white border-[#D4AF37]'
                : 'bg-[#1D1B28] text-[#D4AF37] border-[#282537] hover:border-[#D4AF37]'
            }`}
          >
            <Shield className="w-3.5 h-3.5" />
            <span className="hidden lg:inline">{isAdmin ? 'Exit Admin' : 'Admin'}</span>
          </Link>
        </div>
      </div>
    </header>
  );
};

export const App: React.FC = () => {
  return (
    <BrowserRouter>
      <div className="min-h-screen bg-[#08080B] text-white flex flex-col">
        <WebHeader />
        <main className="flex-1 flex flex-col">
          <AppRoutes />
        </main>
        <footer className="border-t border-[#282537] bg-[#0A0912] py-4 px-4 text-center text-xs text-[#706D7A]">
          <p>© 2026 ATLAS LION. All rights reserved. Ultra Low-Latency Global IPTV Streaming Architecture.</p>
        </footer>
      </div>
    </BrowserRouter>
  );
};

export default App;
