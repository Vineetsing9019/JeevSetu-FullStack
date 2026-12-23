// If any screen crashes while drawing (a bug, or odd data from the server), React would show a white page.
// This catches the crash and shows a friendly screen with "Reload" and "Go home" instead.
// It has to be a class component: React has no hook for catching render errors.
import { Component } from 'react';
import { BASE } from '../api';

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { crashed: false };
  }

  static getDerivedStateFromError() {
    return { crashed: true };
  }

  componentDidCatch(error, info) {
    console.error('Screen crashed:', error, info.componentStack);
  }

  render() {
    if (!this.state.crashed) return this.props.children;
    return (
      <div className="crash" role="alert">
        <p className="crash-emoji" aria-hidden="true">🐾</p>
        <h1>Something went wrong</h1>
        <p>Sorry, this screen stopped working. Reload to try again.</p>
        <button type="button" className="b b-primary b-block" onClick={() => window.location.reload()}>Reload</button>
        <button type="button" className="b b-line b-block" onClick={() => { window.location.href = BASE; }}>Go home</button>
      </div>
    );
  }
}
