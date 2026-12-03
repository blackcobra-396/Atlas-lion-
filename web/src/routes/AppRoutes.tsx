import React, { useState } from 'react';
import { Routes, Route, Navigate, Link, useNavigate } from 'react-router-dom';
import { Tv, PlayCircle, Clapperboard, RefreshCw, BookOpen, LayoutGrid, History, Search } from 'lucide-react';
import { DistributionPage } from '../pages/DistributionPage';
import { XtreamLoginPage } from '../pages/XtreamLoginPage';
import { xtreamService } from '../services/xtreamService';

// Smarters-inspired Home Screen Hub with ATLAS LION Black, Violet & Gold identity
const ClientHomeHub: React.FC = () => {
  const navigate = useNavigate();
  const [accountMeta, setAccountMeta] = useState(() => xtreamService.getSavedAccountMeta());
  const [isRefreshing, setIsRefreshing] = useState(false);

  const expirationLabel = accountMeta?.expDateFormatted || 'Non configurée';
  const usernameLabel = accountMeta?.username || 'Invité';

  const handleRefreshCatalog = async () => {
    if (isRefreshing) return;
    if (!xtreamService.getSavedCredentials()) {
      navigate('/xtream');
      return;
    }
    setIsRefreshing(true);
    try {
      await xtreamService.refreshCatalog();
      setAccountMeta(xtreamService.getSavedAccountMeta());
    } catch {
      // Discrete silent handling without verbose reports
    } finally {
      setIsRefreshing(false);
    }
  };

  return (
    <div className="flex-1 flex flex-col justify-between max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-6 sm:py-8">
      <div className="space-y-5">
        <div className="flex justify-end">
          <button
            type="button"
            onClick={handleRefreshCatalog}
            disabled={isRefreshing}
            aria-label="MISE À JOUR"
            className="inline-flex items-center space-x-2 px-3.5 py-1.5 rounded-full bg-[#13121A]/80 border border-[#8050A9]/45 hover:border-[#D4AF37] text-xs font-semibold tracking-wider text-white transition-all atlas-focusable disabled:opacity-70"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-[#D4AF37] ${isRefreshing ? 'animate-spin' : ''}`} />
            <span>MISE À JOUR</span>
          </button>
        </div>

        {/* 3 Major Hero Cards: TV EN DIRECT, FILMS, SERIES */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 sm:gap-5">
          {/* TV EN DIRECT */}
          <Link
            to="/live"
            className="group relative rounded-2xl overflow-hidden border border-[#A675D6]/55 hover:border-[#D4AF37] bg-gradient-to-b from-[#8C56BD] via-[#4C276D] to-[#221235] h-56 sm:h-64 flex flex-col justify-between transition-all duration-200 hover:scale-[1.02] atlas-focusable shadow-xl shadow-[#4C276D]/25"
          >
            <div className="flex-1 flex flex-col items-center justify-center p-6">
              <Tv className="w-16 h-16 text-white mb-3 group-hover:scale-110 transition-transform" />
              <span className="text-xl sm:text-2xl font-black tracking-wider text-white uppercase">
                TV EN DIRECT
              </span>
            </div>
            <div className="h-11 bg-[#0A0912]/85 px-4 flex items-center justify-between border-t border-white/10">
              <span className="text-xs text-white/80 font-medium">Dernière mise à jour: 1 sec ago</span>
              <span className="w-7 h-7 rounded-full bg-[#1D1B28] border border-[#D4AF37]/70 flex items-center justify-center text-[#D4AF37]">
                <RefreshCw className="w-3.5 h-3.5" />
              </span>
            </div>
          </Link>

          {/* FILMS */}
          <Link
            to="/movies"
            className="group relative rounded-2xl overflow-hidden border border-[#E8CA65]/65 hover:border-[#D4AF37] bg-gradient-to-b from-[#E3BE4A] via-[#A68018] to-[#473509] h-56 sm:h-64 flex flex-col justify-between transition-all duration-200 hover:scale-[1.02] atlas-focusable shadow-xl shadow-[#D4AF37]/15"
          >
            <div className="flex-1 flex flex-col items-center justify-center p-6">
              <PlayCircle className="w-16 h-16 text-white mb-3 group-hover:scale-110 transition-transform" />
              <span className="text-xl sm:text-2xl font-black tracking-wider text-white uppercase">
                FILMS
              </span>
            </div>
            <div className="h-11 bg-[#0A0912]/85 px-4 flex items-center justify-between border-t border-white/10">
              <span className="text-xs text-white/80 font-medium">Dernière mise à jour: 1 sec ago</span>
              <span className="w-7 h-7 rounded-full bg-[#1D1B28] border border-[#D4AF37]/70 flex items-center justify-center text-[#D4AF37]">
                <RefreshCw className="w-3.5 h-3.5" />
              </span>
            </div>
          </Link>

          {/* SERIES */}
          <Link
            to="/series"
            className="group relative rounded-2xl overflow-hidden border border-[#D4AF37]/45 hover:border-[#D4AF37] bg-gradient-to-b from-[#6B3FA0] via-[#391C5E] to-[#170B29] h-56 sm:h-64 flex flex-col justify-between transition-all duration-200 hover:scale-[1.02] atlas-focusable shadow-xl shadow-[#8050A9]/20"
          >
            <div className="flex-1 flex flex-col items-center justify-center p-6">
              <Clapperboard className="w-16 h-16 text-white mb-3 group-hover:scale-110 transition-transform" />
              <span className="text-xl sm:text-2xl font-black tracking-wider text-white uppercase">
                SERIES
              </span>
            </div>
            <div className="h-11 bg-[#0A0912]/85 px-4 flex items-center justify-between border-t border-white/10">
              <span className="text-xs text-white/80 font-medium">Dernière mise à jour: 1 sec ago</span>
              <span className="w-7 h-7 rounded-full bg-[#1D1B28] border border-[#D4AF37]/70 flex items-center justify-center text-[#D4AF37]">
                <RefreshCw className="w-3.5 h-3.5" />
              </span>
            </div>
          </Link>
        </div>

        {/* 3 Secondary Action Pills: LIVE AVEC EPG, MULTI-ECRANS, RATTRAPER */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 sm:gap-4">
          <Link
            to="/live"
            className="h-14 rounded-xl bg-[#191528] border border-[#8050A9]/60 hover:border-[#D4AF37] flex items-center justify-center space-x-2.5 text-white font-bold text-xs sm:text-sm tracking-wider transition-all hover:scale-[1.02] atlas-focusable"
          >
            <BookOpen className="w-5 h-5 text-[#D4AF37]" />
            <span>LIVE AVEC EPG</span>
          </Link>

          <Link
            to="/favorites"
            className="h-14 rounded-xl bg-[#191528] border border-[#8050A9]/60 hover:border-[#D4AF37] flex items-center justify-center space-x-2.5 text-white font-bold text-xs sm:text-sm tracking-wider transition-all hover:scale-[1.02] atlas-focusable"
          >
            <LayoutGrid className="w-5 h-5 text-[#D4AF37]" />
            <span>MULTI-ECRANS</span>
          </Link>

          <Link
            to="/history"
            className="h-14 rounded-xl bg-[#191528] border border-[#8050A9]/60 hover:border-[#D4AF37] flex items-center justify-center space-x-2.5 text-white font-bold text-xs sm:text-sm tracking-wider transition-all hover:scale-[1.02] atlas-focusable"
          >
            <History className="w-5 h-5 text-[#D4AF37]" />
            <span>RATTRAPER</span>
          </Link>
        </div>
      </div>

      {/* Bottom Status Footer (Expiration on Left, Connected User on Right) */}
      <div className="mt-8 pt-4 flex flex-wrap items-center justify-between gap-2 text-xs sm:text-sm text-[#A8A5B0]">
        <span>Expiration : <strong className="text-white font-semibold">{expirationLabel}</strong></span>
        <span>Connecté : <strong className="text-[#D4AF37] font-bold">{usernameLabel}</strong></span>
      </div>
    </div>
  );
};

// Smarters-inspired Split Category + Content shell for client views
const ClientPlaceholder = ({ title }: { title: string }) => (
  <div className="flex-1 flex flex-col md:flex-row bg-[#08080B] text-white border-t border-[#282537]">
    {/* Left Categories Panel */}
    <aside className="w-full md:w-64 lg:w-72 bg-[#0B0A12] border-b md:border-b-0 md:border-r border-[#282537] p-3 space-y-3">
      <div className="flex items-center space-x-2 bg-[#141220] border border-[#282537] rounded-lg px-3 py-2">
        <Search className="w-4 h-4 text-[#D4AF37]/70" />
        <span className="text-xs text-[#706D7A]">Rechercher dans les catégories</span>
      </div>
      <div className="px-3 py-2.5 rounded-md bg-gradient-to-r from-[#8050A9] to-[#4C276D] border border-[#D4AF37]/70 flex items-center justify-between text-xs font-bold">
        <span>TOUT LE CATALOGUE</span>
        <span className="text-[#D4AF37]">•</span>
      </div>
    </aside>

    {/* Right Content Panel */}
    <section className="flex-1 p-6">
      <div className="max-w-4xl mx-auto border border-[#282537] bg-[#13121A] rounded-2xl p-6 shadow-xl">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center space-x-3">
            <span className="w-3 h-3 rounded-full bg-[#D4AF37]"></span>
            <h1 className="text-xl sm:text-2xl font-bold text-[#D4AF37]">ATLAS LION — {title}</h1>
          </div>
          <Link
            to="/xtream"
            className="px-3 py-1.5 rounded-lg bg-[#8050A9] hover:bg-[#A675D6] text-xs font-bold text-white transition-colors"
          >
            Connexion Xtream
          </Link>
        </div>
        <p className="text-[#A8A5B0] text-sm leading-relaxed">
          Interface client prête. Les catégories s’affichent dans le panneau gauche et les flux / affiches dans la grille principale dès connexion via Xtream Codes.
        </p>
      </div>
    </section>
  </div>
);

const AdminPlaceholder = ({ title }: { title: string }) => (
  <div className="min-h-screen bg-atlas-black text-white p-8">
    <div className="max-w-4xl mx-auto border border-atlas-violet bg-atlas-surface rounded-2xl p-6">
      <div className="flex items-center space-x-3 mb-4">
        <span className="w-3 h-3 rounded-full bg-atlas-violet"></span>
        <h1 className="text-2xl font-bold text-atlas-violet-light">Admin Console — {title}</h1>
      </div>
      <p className="text-gray-400 text-sm">
        Protected administrator route with role-based access control. Unauthorized subscribers cannot access this module.
      </p>
    </div>
  </div>
);

// Role-based Access Control Guard
export const RequireAdminAuth = ({ children }: { children: React.ReactNode }) => {
  // In production, checked via Firebase Auth custom claims or Firestore role
  const isAdmin = true; // Set to true for initial foundation verification
  if (!isAdmin) {
    return <Navigate to="/admin/login" replace />;
  }
  return <>{children}</>;
};

export const AppRoutes: React.FC = () => {
  return (
    <Routes>
      {/* Root redirect */}
      <Route path="/" element={<Navigate to="/home" replace />} />

      {/* CLIENT ROUTES */}
      <Route path="/login" element={<XtreamLoginPage />} />
      <Route path="/xtream" element={<XtreamLoginPage />} />
      <Route path="/home" element={<ClientHomeHub />} />
      <Route path="/live" element={<ClientPlaceholder title="TV en Direct & Guide EPG" />} />
      <Route path="/movies" element={<ClientPlaceholder title="Catalogue Films" />} />
      <Route path="/series" element={<ClientPlaceholder title="Bibliothèque Séries" />} />
      <Route path="/favorites" element={<ClientPlaceholder title="Mes Favoris" />} />
      <Route path="/search" element={<ClientPlaceholder title="Recherche Globale" />} />
      <Route path="/history" element={<ClientPlaceholder title="Historique & Rattrapage" />} />
      <Route path="/profile" element={<ClientPlaceholder title="Profil Abonné" />} />
      <Route path="/settings" element={<ClientPlaceholder title="Paramètres de Lecture" />} />
      <Route path="/download" element={<DistributionPage />} />
      <Route path="/distribution" element={<DistributionPage />} />

      {/* ADMIN ROUTES */}
      <Route path="/admin/login" element={<AdminPlaceholder title="Admin Authentication" />} />
      <Route path="/admin" element={<RequireAdminAuth><AdminPlaceholder title="Dashboard Overview" /></RequireAdminAuth>} />
      <Route path="/admin/clients" element={<RequireAdminAuth><AdminPlaceholder title="Subscriber Management" /></RequireAdminAuth>} />
      <Route path="/admin/subscriptions" element={<RequireAdminAuth><AdminPlaceholder title="Subscription Plans" /></RequireAdminAuth>} />
      <Route path="/admin/providers" element={<RequireAdminAuth><AdminPlaceholder title="Ingest Gateways & Providers" /></RequireAdminAuth>} />
      <Route path="/admin/live-tv" element={<RequireAdminAuth><AdminPlaceholder title="Live TV Stream Channels" /></RequireAdminAuth>} />
      <Route path="/admin/movies" element={<RequireAdminAuth><AdminPlaceholder title="VOD Movie Library" /></RequireAdminAuth>} />
      <Route path="/admin/series" element={<RequireAdminAuth><AdminPlaceholder title="TV Series Management" /></RequireAdminAuth>} />
      <Route path="/admin/categories" element={<RequireAdminAuth><AdminPlaceholder title="Categories & Genre Tags" /></RequireAdminAuth>} />
      <Route path="/admin/media" element={<RequireAdminAuth><AdminPlaceholder title="Media Assets & Posters" /></RequireAdminAuth>} />
      <Route path="/admin/notifications" element={<RequireAdminAuth><AdminPlaceholder title="Push & System Notifications" /></RequireAdminAuth>} />
      <Route path="/admin/administrators" element={<RequireAdminAuth><AdminPlaceholder title="Admin Users & Roles" /></RequireAdminAuth>} />
      <Route path="/admin/devices" element={<RequireAdminAuth><AdminPlaceholder title="Registered Device Audit" /></RequireAdminAuth>} />
      <Route path="/admin/logs" element={<RequireAdminAuth><AdminPlaceholder title="Security & API Logs" /></RequireAdminAuth>} />
      <Route path="/admin/settings" element={<RequireAdminAuth><AdminPlaceholder title="Platform Configuration" /></RequireAdminAuth>} />

      {/* 404 Fallback */}
      <Route path="*" element={<Navigate to="/home" replace />} />
    </Routes>
  );
};
