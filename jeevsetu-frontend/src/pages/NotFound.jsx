// Any link that does not exist
import { useNavigate } from 'react-router-dom';
import { AppBar, Body, Button, Empty, Screen, useTitle } from '../ui';

export default function NotFound() {
  useTitle('Page not found');
  const nav = useNavigate();
  return (
    <Screen>
      <AppBar title="" />
      <Body>
        <Empty emoji="🐾" title="Page not found" text="This link is wrong or old.">
          <Button onClick={() => nav('/', { replace: true })}>Go home</Button>
        </Empty>
      </Body>
    </Screen>
  );
}
