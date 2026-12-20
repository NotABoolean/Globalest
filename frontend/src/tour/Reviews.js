import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { createReview, getReviews } from '../api';
import { Skeleton } from '../components/Skeleton';
import { Button, Field, T } from '../components/ui';
import { plural } from '../format';
import { colors, radius } from '../theme';
import { useToast } from '../toast';

const STAR = 'M12 2.5l2.9 6.1 6.6.9-4.8 4.6 1.2 6.6L12 17.5l-5.9 3.2 1.2-6.6L2.5 9.5l6.6-.9z';
const WORDS = ['', 'Malo', 'Regular', 'Bien', 'Muy bien', 'Excelente'];

/** Estrellas. Con "onChange" se pueden pulsar para puntuar. */
export function Stars({ value, count = 5, size = 20, onChange }) {
  return (
    <View
      style={{ flexDirection: 'row', gap: onChange ? 4 : 2 }}
      accessibilityLabel={onChange ? undefined : `${value} de ${count} estrellas`}
    >
      {Array.from({ length: count }, (_, i) => {
        const star = (
          <Svg width={size} height={size} viewBox="0 0 24 24" aria-hidden>
            <Path d={STAR} fill={i < Math.round(value) ? colors.star : colors.line} />
          </Svg>
        );
        if (!onChange) return <View key={i}>{star}</View>;
        return (
          <Pressable
            key={i}
            role="radio"
            aria-checked={value === i + 1}
            accessibilityLabel={`${plural(i + 1, 'estrella')}: ${WORDS[i + 1]}`}
            hitSlop={4}
            onPress={() => onChange(i + 1)}
          >
            {star}
          </Pressable>
        );
      })}
    </View>
  );
}

/** La nota media, las opiniones y el formulario para dejar la tuya. */
export default function Reviews({ tourId, summary, canWrite, onChange }) {
  const toast = useToast();
  const [rating, setRating] = useState(0);
  const [comment, setComment] = useState('');
  const [sending, setSending] = useState(false);

  async function send() {
    setSending(true);
    try {
      await createReview(tourId, { rating, comment: comment.trim() || null });
      setRating(0);
      setComment('');
      toast('Gracias por tu opinión.');
      onChange(await getReviews(tourId));
    } catch (err) {
      toast(err);
    } finally {
      setSending(false);
    }
  }

  return (
    <View style={{ gap: 18 }}>
      <T variant="heading">Opiniones</T>
      {!summary && <Skeleton style={{ height: 80 }} />}
      {summary?.totalReviews === 0 && <T color="soft">Nadie ha opinado todavía.</T>}
      {summary?.totalReviews > 0 && (
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 14 }}>
          <T variant="hero" style={{ fontSize: 46 }}>{summary.averageRating.toFixed(1).replace('.', ',')}</T>
          <View>
            <Stars value={summary.averageRating} />
            <T variant="small" color="soft">{plural(summary.totalReviews, 'opinión', 'opiniones')}</T>
          </View>
        </View>
      )}

      {canWrite && (
        <View style={styles.form}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 14, flexWrap: 'wrap' }}>
            <Stars value={rating} size={34} onChange={setRating} />
            <T variant="small" color="soft">{WORDS[rating] || '¿Cómo fue?'}</T>
          </View>
          {rating > 0 && (
            <>
              <Field label="Cuéntalo (opcional)" value={comment} onChangeText={setComment} multiline maxLength={1000} placeholder="Qué te gustó, qué mejorarías…" />
              <Button small title="Publicar opinión" loading={sending} onPress={send} style={{ alignSelf: 'flex-start' }} />
            </>
          )}
        </View>
      )}

      {summary?.reviews.map((review) => (
        <View key={review.id} style={styles.review}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
            <Stars value={review.rating} size={16} />
            <T variant="small" color="soft">
              {new Date(review.createdAt).toLocaleDateString('es-ES', { month: 'long', year: 'numeric' })}
            </T>
          </View>
          {review.comment && <T style={{ maxWidth: 680 }}>{review.comment}</T>}
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  form: { gap: 16, padding: 18, borderRadius: radius.lg, backgroundColor: colors.mist },
  review: { gap: 6, paddingTop: 18, borderTopWidth: 1, borderTopColor: colors.line },
});
