import { Redirect, router } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import { View } from 'react-native';
import { ASSISTANT_ENABLED, getAssistantUsage, recommendTours, type AssistantAnswer } from '../api';
import SubPage from '../components/SubPage';
import TourCard from '../components/TourCard';
import { Button, Empty, Field, T } from '../components/ui';
import { lang, tr } from '../i18n';
import SeoHead from '../seo/SeoHead';
import { useSession } from '../session';

const MIN_LENGTH = 3;
const MAX_LENGTH = 300;

type Result = { wish: string; answer?: AssistantAnswer; error?: string };

/**
 * El asistente para quien no sabe qué buscar. Es una prueba: no sale en ningún menú y solo existe en la web con
 * EXPO_PUBLIC_ASSISTANT=true.
 */
export default function Assistant() {
  const { user, ready } = useSession();
  if (!ASSISTANT_ENABLED) return <Redirect href="/" />;
  return (
    <SubPage title={tr('¿Qué te apetece?')} parent="/">
      <SeoHead title={tr('¿Qué te apetece?')} noIndex />
      {user && <Ask />}
      {ready && !user && (
        <Empty
          icon="compass"
          title={tr('Entra en tu cuenta para probar el asistente.')}
          action={<Button title={tr('Entrar')} onPress={() => router.navigate('/cuenta')} />}
        />
      )}
    </SubPage>
  );
}

function Ask() {
  const [text, setText] = useState('');
  const [remaining, setRemaining] = useState<number | null>(null);
  const [result, setResult] = useState<Result | null>(null);
  const [busy, setBusy] = useState(false);
  const sending = useRef(false); // "busy" tarda un instante en llegar al botón; esto no

  // Si no se puede saber cuántas quedan, no se enseña el número. Lo demás funciona igual.
  const latest = useRef(0); // cuál es el dato más nuevo: una respuesta lenta no debe pisar otra posterior
  const refreshRemaining = () => {
    const turn = ++latest.current;
    getAssistantUsage().then((usage) => { if (turn === latest.current) setRemaining(usage.remainingToday); }, () => {});
  };
  useEffect(() => {
    refreshRemaining();
  }, []);

  const wish = text.trim();
  const valid = wish.length >= MIN_LENGTH;

  async function send() {
    if (!valid || sending.current) return;
    sending.current = true;
    setBusy(true);
    try {
      const answer = await recommendTours(wish, lang);
      latest.current += 1;
      setRemaining(answer.remainingToday);
      setResult({ wish, answer });
    } catch (err) {
      setResult({ wish, error: err instanceof Error ? err.message : String(err) });
      refreshRemaining(); // una consulta fallida también cuenta
    } finally {
      sending.current = false;
      setBusy(false);
    }
  }

  return (
    <>
      <View style={{ gap: 14 }}>
        <Field
          label={tr('Cuéntalo con tus palabras')}
          placeholder={tr('Algo tranquilo, con historia y sin multitudes')}
          hint={tr('Tu frase se envía a un servicio de IA. No escribas datos personales.')}
          value={text}
          onChangeText={setText}
          onSubmitEditing={send}
          maxLength={MAX_LENGTH}
          returnKeyType="search"
        />
        <Button title={tr('Buscar')} icon="search" loading={busy} disabled={!valid} onPress={send} />
        {remaining !== null && (
          <T variant="small" color="soft">{tr('Consultas que te quedan hoy: {n}', { n: remaining })}</T>
        )}
      </View>
      <View accessibilityLiveRegion="polite">{result && <Answer {...result} />}</View>
    </>
  );
}

function Answer({ wish, answer, error }: Result) {
  const searchButton = <Button kind="quiet" title={tr('Ir al buscador')} onPress={() => router.navigate('/')} />;
  if (!answer) return <Empty icon="alert-circle" title={error ?? ''} action={searchButton} />;
  if (!answer.recommendations.length) {
    return (
      <Empty
        icon="compass"
        title={tr('No he encontrado ningún tour que encaje. Prueba a contarlo de otra forma.')}
        action={searchButton}
      />
    );
  }
  return (
    <View style={{ gap: 24 }}>
      <View style={{ gap: 4 }}>
        <T variant="heading">{`«${wish}»`}</T>
        {answer.route === 'SEARCH' && <T variant="small" color="soft">{tr('Resultados del buscador, sin IA')}</T>}
      </View>
      {answer.recommendations.map(({ tour, reason, quote }) => (
        <View key={tour.id} style={{ gap: 10 }}>
          <TourCard tour={tour} row />
          {reason && <T>{reason}</T>}
          {quote && <T color="soft">{`«${quote}»`}</T>}
        </View>
      ))}
    </View>
  );
}
