// Profile: your details and every extra setting, kept off the main screens.
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth';
import { useViewer } from '../location';
import { usePulse } from '../pulse';
import { useToast } from '../toast';
import { LocationSheet, RadiusSheet, radiusText } from '../shell';
import { appShareLink, shareApp } from '../whatsapp';
import { AppBar, Avatar, Body, Row, Screen, TabBar, useTitle } from '../ui';

export default function Profile() {
  useTitle('Profile');
  const { user, isAdmin, logout } = useAuth();
  const { viewer, radiusKm } = useViewer();
  const { unseen } = usePulse();
  const toast = useToast();
  const nav = useNavigate();
  const [sheet, setSheet] = useState(null);
  const shut = () => setSheet(null);

  const signOut = () => {
    logout();
    toast.show('Logged out');
    nav('/login', { replace: true });
  };

  return (
    <Screen>
      <AppBar title="Profile" back={false} />
      <Body>
        <div className="profile-card">
          <Avatar name={user.name} size={60} />
          <div className="profile-text">
            <h2>{user.name}</h2>
            <p>{isAdmin ? 'Admin' : 'Animal helper'}{user.city ? ` · ${user.city}` : ''}</p>
            <small>{user.email}</small>
          </div>
        </div>

        <div className="group">
          <Row icon="pin" title="My location" value={viewer.real ? 'Live' : viewer.name.replace(' station', '')} onClick={() => setSheet('loc')} />
          {!isAdmin && <Row icon="target" title="Show SOS within" value={radiusText(radiusKm)} onClick={() => setSheet('radius')} />}
          <Row icon="bell" title="Notifications" value={unseen ? `${unseen} new` : ''} to="/notifications" />
        </div>

        {isAdmin && (
          <>
            <p className="group-label">Admin</p>
            <div className="group">
              <Row icon="flag" title="Fake reports" to="/admin/flagged" />
              <Row icon="users" title="Users" to="/admin/users" />
              <Row icon="clinic" title="Manage clinics" to="/admin/clinics" />
              <Row icon="phone" title="Manage helplines" to="/admin/helplines" />
            </div>
          </>
        )}

        <p className="group-label">Help</p>
        <div className="group">
          <Row icon="clinic" title="Vet clinics near me" to="/clinics" />
          <Row icon="help" title="First aid & help" to="/help" />
          <Row icon="phone" title="Helplines" to="/helplines" />
          <Row icon="share" title="Share JeevSetu with friends" href={appShareLink()} onClick={shareApp} />
        </div>

        <p className="group-label">Account</p>
        <div className="group">
          <Row icon="edit" title="Edit profile" to="/profile/edit" />
          <Row icon="lock" title="Change password" to="/profile/password" />
          <Row icon="logout" title="Log out" danger chevron={false} onClick={signOut} />
        </div>
        <p className="version">JeevSetu v1.0 · free and open for everyone</p>
      </Body>
      <TabBar />

      <LocationSheet open={sheet === 'loc'} onClose={shut} />
      <RadiusSheet open={sheet === 'radius'} onClose={shut} />
    </Screen>
  );
}
