// One clinic: map, type, 24x7, distance. Main button: Get directions. GET /api/clinics/{id}?lat&lng
import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';

const LinkTo = ({ to, children }) => <Link className="b b-line" to={to}>{children}</Link>;
import { api, query, useFresh } from '../api';
import { useViewer } from '../location';
import { CLINIC_ICON, CLINIC_TYPES, isDemoPhone } from '../meta';
import { directionsLink, fmtKm } from '../geo';
import { CaseMap } from '../map';
import { helpChat, myPlace } from '../whatsapp';
import { AppBar, Body, Empty, Foot, LinkButton, LoadError, Loading, Screen, Tag, WaButton, useTitle } from '../ui';

export default function ClinicDetails() {
  const { id } = useParams();
  const { viewer, knowsPlace } = useViewer();
  // opened from an SOS ("Vet clinics nearby"): { id, code, place } of that SOS, for the WhatsApp message
  const sos = useLocation().state?.sos;
  const [k, setK] = useState(null);
  const [error, setError] = useState('');
  useTitle(k ? k.name : 'Clinic');

  const load = useCallback(async () => {
    setError('');
    try {
      setK(await api('/clinics/' + id + query({ lat: viewer.lat, lng: viewer.lng })));
    } catch (e) {
      setError(e.status === 404 ? 'not-found' : e.message);
    }
  }, [id, viewer.lat, viewer.lng]);
  useEffect(() => { load(); }, [load]);
  useFresh(load); // a saved copy was shown: load again when the real answer arrives

  if (error === 'not-found') {
    return <Screen><AppBar title="Clinic" /><Body><Empty emoji="🏥" title="Clinic not found" text="It may have been deleted."><LinkTo to="/clinics">See all clinics</LinkTo></Empty></Body></Screen>;
  }
  if (!k) {
    return <Screen><AppBar title="Clinic" /><Body>{error ? <LoadError message={error} onRetry={load} /> : <Loading kind="case" />}</Body></Screen>;
  }

  const demoPhone = isDemoPhone(k);
  return (
    <Screen>
      <AppBar title={k.name} sub={CLINIC_TYPES[k.type]} />
      <Body>
        <div className="clinic-map">
          <CaseMap clinics={[k]} viewer={viewer} height={220} maxZoom={15} />
        </div>
        <div className="case-head">
          <h1>{CLINIC_ICON[k.type]} {k.name}</h1>
          <div className="case-head-meta">
            {k.open24h ? <Tag tone="green">Open 24x7</Tag> : <Tag tone="grey">Day time</Tag>}
            {k.demo && <Tag tone="grey">Demo clinic</Tag>}
            {k.distanceKm != null && <span>{fmtKm(k.distanceKm)} from you</span>}
          </div>
        </div>
        <section className="box">
          <dl className="kv">
            <dt>Type</dt><dd>{CLINIC_TYPES[k.type]}</dd>
            <dt>Area</dt><dd>{k.area}, {k.city}</dd>
            <dt>Address</dt><dd>{k.address}</dd>
            <dt>Phone</dt><dd>{demoPhone ? <>{k.phone} <small className="text-muted">(demo number)</small></> : k.phone}</dd>
          </dl>
          {!demoPhone && (
            <span className="contact-btns">
              <LinkButton size="sm" icon="phone" href={`tel:${k.phone}`}>Call {k.phone}</LinkButton>
              <WaButton size="sm" href={helpChat(k, sos?.place || myPlace(viewer, knowsPlace), sos)}>WhatsApp</WaButton>
            </span>
          )}
        </section>
        <p className="page-hint">Call before you go: opening hours can change.</p>
      </Body>
      <Foot><LinkButton variant="primary" block icon="nav" href={directionsLink(k.latitude, k.longitude)}>Get directions</LinkButton></Foot>
    </Screen>
  );
}
