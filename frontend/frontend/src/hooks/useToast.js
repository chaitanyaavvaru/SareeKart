import { useContext } from 'react';
import { ToastContext } from '../context/toastContext';

const NOOP_TOAST = {
  showToast: () => {},
  dismissToast: () => {},
  success: () => {},
  error: () => {},
  warning: () => {},
  info: () => {},
};

export function useToast() {
  return useContext(ToastContext) || NOOP_TOAST;
}
