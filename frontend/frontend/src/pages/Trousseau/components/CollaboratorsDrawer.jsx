import { useState } from 'react';
import { X, UserPlus, Copy, Check, MessageCircle, Trash2, Shield, Loader2, Users } from 'lucide-react';

export default function CollaboratorsDrawer({
  isOpen,
  onClose,
  collaborators = [],
  onAddCollaborator,
  onRevokeCollaborator,
  boardTitle,
}) {
  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [copiedToken, setCopiedToken] = useState(null);
  const [error, setError] = useState(null);

  if (!isOpen) return null;

  const handleInvite = async (e) => {
    e.preventDefault();
    if (!name.trim()) return;

    setSubmitting(true);
    setError(null);
    try {
      await onAddCollaborator({
        name: name.trim(),
        phone: phone.trim() || null,
        email: email.trim() || null,
      });
      setName('');
      setPhone('');
      setEmail('');
    } catch (err) {
      setError(typeof err === 'string' ? err : err?.message || 'Failed to invite family member.');
    } finally {
      setSubmitting(false);
    }
  };

  const copyShareLink = (token) => {
    const url = `${window.location.origin}/trousseau/share/${token}`;
    if (navigator.clipboard?.writeText) {
      Promise.resolve(navigator.clipboard.writeText(url)).catch(() => {});
    }
    setCopiedToken(token);
    setTimeout(() => setCopiedToken(null), 2500);
  };

  const getWhatsAppUrl = (col) => {
    const shareUrl = `${window.location.origin}/trousseau/share/${col.shareToken}`;
    const message = `Namaste ${col.name}! 🙏\nI have created our wedding trousseau wishlist "${boardTitle}" on SareeKart. Please take a look at the shortlisted sarees and vote on your favorite looks here:\n${shareUrl}`;
    const cleanPhone = (col.phone || '').replace(/[^0-9]/g, '');
    return `https://wa.me/${cleanPhone}?text=${encodeURIComponent(message)}`;
  };

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-black/50 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white max-w-md w-full h-full flex flex-col shadow-2xl border-l border-[#E6DFD3] animate-in slide-in-from-right duration-300">
        {/* Drawer Header */}
        <div className="p-6 border-b border-[#E6DFD3] flex items-center justify-between bg-[#FAF8F5]">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-widest text-[#C89B3C]">
              Family Collaboration & Voting
            </span>
            <h3 className="font-serif text-lg font-bold text-[#2B0F1E] flex items-center gap-2">
              <Users className="w-5 h-5 text-[#2B0F1E]" />
              Invited Family & Friends
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-2 rounded-xl text-gray-400 hover:text-gray-700 hover:bg-black/5 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Drawer Body */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">
          {error && (
            <div className="p-3 text-xs bg-rose-50 text-rose-700 rounded-xl border border-rose-200">
              {error}
            </div>
          )}

          {/* Invite New Collaborator Form */}
          <div className="bg-[#FAF8F5] border border-[#E6DFD3] p-4 rounded-2xl space-y-3">
            <h4 className="text-xs font-bold uppercase tracking-wider text-[#2B0F1E] flex items-center gap-1.5">
              <UserPlus className="w-4 h-4 text-[#C89B3C]" />
              Invite New Family Member
            </h4>

            <form onSubmit={handleInvite} className="space-y-3">
              <div>
                <input
                  type="text"
                  required
                  placeholder="Full Name (e.g. Amma, Sunita Aunty)"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-[#E6DFD3] bg-white text-xs outline-none focus:border-[#C89B3C]"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <input
                  type="tel"
                  placeholder="WhatsApp Mobile"
                  value={phone}
                  onChange={(e) => setPhone(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-[#E6DFD3] bg-white text-xs outline-none focus:border-[#C89B3C]"
                />
                <input
                  type="email"
                  placeholder="Email (Optional)"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-[#E6DFD3] bg-white text-xs outline-none focus:border-[#C89B3C]"
                />
              </div>

              <button
                type="submit"
                disabled={submitting || !name.trim()}
                className="w-full py-2.5 rounded-xl text-xs font-bold uppercase tracking-wider bg-[#2B0F1E] text-white hover:bg-[#3D142A] transition-colors disabled:opacity-50 flex items-center justify-center gap-2 cursor-pointer shadow-xs"
              >
                {submitting ? (
                  <Loader2 className="w-4 h-4 animate-spin text-[#C89B3C]" />
                ) : (
                  <UserPlus className="w-4 h-4 text-[#C89B3C]" />
                )}
                <span>Generate Private Voting Link</span>
              </button>
            </form>
          </div>

          {/* Collaborator List */}
          <div className="space-y-3">
            <p className="text-[11px] font-bold uppercase tracking-wider text-text-muted">
              Current Collaborators ({collaborators.length})
            </p>

            {collaborators.length === 0 ? (
              <p className="text-xs text-text-muted italic text-center py-6">
                No family members invited yet. Invite your mother, sisters, or cousins to review your wedding ensemble!
              </p>
            ) : (
              <div className="space-y-3">
                {collaborators.map((col) => {
                  const isRevoked = col.status === 'REVOKED';
                  const isCopied = copiedToken === col.shareToken;

                  return (
                    <div
                      key={col.id}
                      className={`p-3.5 rounded-2xl border transition-all space-y-2.5 ${
                        isRevoked
                          ? 'bg-gray-50 border-gray-200 opacity-60'
                          : 'bg-white border-[#E6DFD3] hover:border-[#C89B3C]/60 shadow-2xs'
                      }`}
                    >
                      <div className="flex items-center justify-between">
                        <div>
                          <p className="font-serif text-sm font-semibold text-[#22181C]">
                            {col.name}
                          </p>
                          <div className="flex items-center gap-2 text-[11px] text-text-muted">
                            {col.phone && <span>{col.phone}</span>}
                            {col.phone && col.email && <span>•</span>}
                            {col.email && <span>{col.email}</span>}
                          </div>
                        </div>

                        <span
                          className={`text-[10px] font-bold px-2 py-0.5 rounded-full uppercase tracking-wider ${
                            col.status === 'ACTIVE'
                              ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                              : col.status === 'REVOKED'
                              ? 'bg-gray-100 text-gray-500 border border-gray-200'
                              : 'bg-amber-50 text-amber-700 border border-amber-200'
                          }`}
                        >
                          {col.status}
                        </span>
                      </div>

                      {/* Share link & actions */}
                      {!isRevoked && col.shareToken && (
                        <div className="pt-2 border-t border-[#E6DFD3]/60 flex items-center justify-between gap-2">
                          <button
                            type="button"
                            onClick={() => copyShareLink(col.shareToken)}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg text-xs font-semibold text-[#22181C] bg-[#FAF8F5] hover:bg-[#FAF8F5]/80 border border-[#E6DFD3] transition-colors cursor-pointer"
                          >
                            {isCopied ? (
                              <>
                                <Check className="w-3.5 h-3.5 text-emerald-600" />
                                <span className="text-emerald-700">Copied!</span>
                              </>
                            ) : (
                              <>
                                <Copy className="w-3.5 h-3.5 text-[#C89B3C]" />
                                <span>Copy Link</span>
                              </>
                            )}
                          </button>

                          {col.phone && (
                            <a
                              href={getWhatsAppUrl(col)}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg text-xs font-semibold text-emerald-700 bg-emerald-50 hover:bg-emerald-100 border border-emerald-200 transition-colors"
                            >
                              <MessageCircle className="w-3.5 h-3.5 fill-current" />
                              <span>WhatsApp</span>
                            </a>
                          )}

                          <button
                            type="button"
                            onClick={() => onRevokeCollaborator(col.id)}
                            title="Revoke collaborator access"
                            className="p-1.5 rounded-lg text-gray-400 hover:text-rose-600 hover:bg-rose-50 transition-colors cursor-pointer ml-auto"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        {/* Drawer Footer */}
        <div className="p-4 border-t border-[#E6DFD3] bg-[#FAF8F5] flex items-center justify-between text-xs text-text-muted">
          <span className="flex items-center gap-1">
            <Shield className="w-3.5 h-3.5 text-[#C89B3C]" />
            256-bit Token Guarded
          </span>
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-1.5 rounded-xl font-semibold text-[#22181C] hover:bg-black/5 transition-colors"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
