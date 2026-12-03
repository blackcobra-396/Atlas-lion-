import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { xtreamService } from '../services/xtreamService';
import { XtreamCredentials, XtreamAccountInfo } from '../types';

export const XtreamLoginPage: React.FC = () => {
  const navigate = useNavigate();

  const [serverUrl, setServerUrl] = useState('');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(true);
  const [showPassword, setShowPassword] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const [savedCreds, setSavedCreds] = useState<XtreamCredentials | null>(null);
  const [savedMeta, setSavedMeta] = useState<XtreamAccountInfo | null>(null);
  const [showForm, setShowForm] = useState(true);

  useEffect(() => {
    const creds = xtreamService.getSavedCredentials();
    const meta = xtreamService.getSavedAccountMeta();
    if (creds) {
      setSavedCreds(creds);
      setServerUrl(creds.serverUrl);
      setUsername(creds.username);
      setPassword(creds.password);
      setSavedMeta(meta);
      setShowForm(false);
    }
  }, []);

  const handleConnect = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    if (!serverUrl.trim() || !username.trim() || !password.trim()) {
      setErrorMessage("Veuillez remplir les 3 champs (URL, Utilisateur, Mot de passe).");
      return;
    }

    setIsLoading(true);
    setErrorMessage(null);

    const creds: XtreamCredentials = {
      serverUrl: serverUrl.trim(),
      username: username.trim(),
      password: password.trim(),
      rememberMe: rememberMe
    };

    try {
      const accountInfo = await xtreamService.authenticate(creds);
      setSavedCreds(creds);
      setSavedMeta(accountInfo);
      navigate('/home');
    } catch (err: any) {
      setErrorMessage(err.message || "Erreur de connexion Xtream Codes.");
    } finally {
      setIsLoading(false);
    }
  };

  const handleClearSaved = () => {
    xtreamService.clearCredentials();
    setSavedCreds(null);
    setSavedMeta(null);
    setServerUrl('');
    setUsername('');
    setPassword('');
    setShowForm(true);
  };

  return (
    <div className="min-h-screen bg-[#08080B] text-white flex items-center justify-center p-4">
      <div className="max-w-md w-full bg-[#121217] border border-[#262633] rounded-3xl p-8 shadow-2xl relative overflow-hidden">
        {/* Subtle decorative gold glow */}
        <div className="absolute top-0 left-1/2 -translate-x-1/2 w-48 h-1 bg-gradient-to-r from-transparent via-[#D4AF37] to-transparent"></div>

        {/* Brand Header */}
        <div className="text-center mb-8">
          <div className="w-16 h-16 mx-auto mb-3 rounded-2xl bg-[#08080B] border border-[#D4AF37] flex items-center justify-center p-2 shadow-lg">
            <span className="text-2xl font-black text-[#D4AF37] tracking-wider">AL</span>
          </div>
          <h1 className="text-2xl font-black tracking-widest text-[#D4AF37]">ATLAS LION</h1>
          <p className="text-xs uppercase tracking-widest text-[#B58BE5] font-semibold mt-1">
            Connexion IPTV Xtream Codes
          </p>
          <p className="text-gray-400 text-xs mt-2">
            Compatible avec vos accès Emega / Dino
          </p>
        </div>

        {/* Saved Session Card (if previously connected) */}
        {savedCreds && !showForm && (
          <div className="mb-6 p-4 rounded-2xl bg-[#1A1A22] border border-[#D4AF37]/50 text-left">
            <div className="flex items-center justify-between mb-2">
              <span className="text-xs font-bold text-gray-400 uppercase tracking-wider">Compte mémorisé</span>
              <span className="text-[10px] bg-green-500/20 text-green-400 border border-green-500/40 px-2 py-0.5 rounded-full font-bold">
                PRÊT
              </span>
            </div>
            <p className="text-base font-bold text-[#D4AF37]">{savedCreds.username}</p>
            <p className="text-xs text-gray-400 truncate">{savedCreds.serverUrl}</p>
            {savedMeta && (
              <p className="text-xs text-gray-300 mt-1">
                Expire le : <span className="font-semibold text-white">{savedMeta.expDateFormatted}</span> • Max écrans : {savedMeta.maxConnections}
              </p>
            )}

            <div className="mt-4 flex flex-col space-y-2">
              <button
                onClick={() => handleConnect()}
                disabled={isLoading}
                className="w-full py-3 bg-gradient-to-r from-[#D4AF37] to-[#AA8520] hover:from-[#F0C955] hover:to-[#C49A28] text-black font-extrabold rounded-xl transition-all shadow-lg flex items-center justify-center space-x-2"
              >
                {isLoading ? (
                  <span className="animate-spin h-5 w-5 border-2 border-black border-t-transparent rounded-full"></span>
                ) : (
                  <span>Ouvrir les chaînes & VOD</span>
                )}
              </button>
              <div className="flex space-x-2">
                <button
                  onClick={() => setShowForm(true)}
                  className="flex-1 py-2 text-xs border border-gray-700 text-gray-300 rounded-lg hover:border-[#D4AF37] transition"
                >
                  Modifier identifiants
                </button>
                <button
                  onClick={handleClearSaved}
                  className="flex-1 py-2 text-xs border border-red-500/40 text-red-400 rounded-lg hover:bg-red-500/10 transition"
                >
                  Déconnexion
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Credentials Form */}
        {showForm && (
          <form onSubmit={handleConnect} className="space-y-4 text-left">
            <div>
              <label className="block text-xs font-bold text-gray-300 mb-1">
                URL du serveur / DNS
              </label>
              <input
                type="text"
                value={serverUrl}
                onChange={(e) => setServerUrl(e.target.value)}
                placeholder="http://dns.example.com:8080"
                className="w-full px-4 py-3 bg-[#08080B] border border-[#262633] focus:border-[#D4AF37] rounded-xl text-white text-sm outline-none transition"
                required
              />
              <span className="text-[10px] text-gray-500 block mt-1">Fourni par votre revendeur IPTV</span>
            </div>

            <div>
              <label className="block text-xs font-bold text-gray-300 mb-1">
                Nom d'utilisateur
              </label>
              <input
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="Identifiant abonné"
                className="w-full px-4 py-3 bg-[#08080B] border border-[#262633] focus:border-[#D4AF37] rounded-xl text-white text-sm outline-none transition"
                required
              />
            </div>

            <div>
              <label className="block text-xs font-bold text-gray-300 mb-1">
                Mot de passe
              </label>
              <div className="relative">
                <input
                  type={showPassword ? 'text' : 'password'}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Mot de passe"
                  className="w-full px-4 py-3 bg-[#08080B] border border-[#262633] focus:border-[#D4AF37] rounded-xl text-white text-sm outline-none transition pr-10"
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-200 text-xs"
                >
                  {showPassword ? 'Masquer' : 'Afficher'}
                </button>
              </div>
            </div>

            <div className="pt-1 space-y-1">
              <div className="flex items-center space-x-2">
                <input
                  type="checkbox"
                  id="rememberMe"
                  checked={rememberMe}
                  onChange={(e) => setRememberMe(e.target.checked)}
                  className="rounded border-gray-700 text-[#D4AF37] focus:ring-[#D4AF37]"
                />
                <label htmlFor="rememberMe" className="text-xs text-gray-300 select-none cursor-pointer">
                  Mémoriser mes identifiants sur cet appareil
                </label>
              </div>
              <p className="text-[11px] text-gray-500 pl-6 leading-tight">
                {rememberMe
                  ? "Conserve la session dans le stockage local du navigateur. Ne l'activez pas sur un terminal partagé."
                  : "Session temporaire : les identifiants seront détruits dès la fermeture du navigateur."}
              </p>
            </div>

            {errorMessage && (
              <div className="p-3 bg-red-500/10 border border-red-500/30 rounded-xl text-red-400 text-xs">
                {errorMessage}
              </div>
            )}

            <button
              type="submit"
              disabled={isLoading}
              className="w-full py-3.5 mt-2 bg-gradient-to-r from-[#D4AF37] to-[#AA8520] hover:from-[#F0C955] hover:to-[#C49A28] text-black font-black rounded-xl transition-all shadow-lg flex items-center justify-center space-x-2 disabled:opacity-50"
            >
              {isLoading ? (
                <span className="animate-spin h-5 w-5 border-2 border-black border-t-transparent rounded-full"></span>
              ) : (
                <span>SE CONNECTER</span>
              )}
            </button>

            {savedCreds && (
              <button
                type="button"
                onClick={() => setShowForm(false)}
                className="w-full text-center text-xs text-gray-400 hover:text-[#D4AF37] pt-2"
              >
                Annuler et revenir au compte mémorisé
              </button>
            )}
          </form>
        )}

        {/* Information box */}
        <div className="mt-8 pt-4 border-t border-[#262633] text-[11px] text-gray-500 text-center space-y-1">
          <p>ATLAS LION ne stocke aucune vidéo ni flux sur ses serveurs.</p>
          <p>Lecteur multimédia indépendant compatible norme Xtream Codes.</p>
        </div>
      </div>
    </div>
  );
};
