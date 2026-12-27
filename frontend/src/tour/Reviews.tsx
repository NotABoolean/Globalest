import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { createReview, getReviews, type TourReviewsSummary } from '../api';
import Avatar from '../components/Avatar';
import { Skeleton } from '../components/Skeleton';
import { Button, Field, T } from '../components/ui';
import { formatDecimal, plural } from '../format';
import { locale, tr } from '../i18n';
import { colors, radius, useSvgColors } from '../theme';
import { useToast } from '../toast';

const STAR = 'M12 2.5l2.9 6.1 6.6.9-4.8 4.6 1.2 6.6L12 17.5l-5.9 3.2 1.2-6.6L2.5 9.5l6.6-.9z';
const word = (rating: number): string =>
  ['', tr('Malo'), tr('Regular'), tr('Bien'), tr('Muy bien'), tr('Excelente')][rating] ?? '';

/** Estrellas. Con "onChange" se pueden pulsar para puntuar. */
export function Stars({
  value,
  count = 5,
  size = 20,
  onChange,
}: {
  value: number;
  count?: number;
  size?: number;
  onChange?: (rating: number) => void;
}) {
  const svg = useSvgColors();
  return (
    <View
      role={onChange ? 'radiogroup' : undefined}
      style={{ flexDirection: 'row', gap: onChange ? 4 : 2 }}
      accessibilityLabel={
        onChange
          ? tr('Elige una puntuación')
          : tr('{n} de {total} estrellas', { n: formatDecimal(value, 1), total: count })
      }
    >
      {Array.from({ length: count }, (_, i) => {
        const star = (
          <Svg width={size} height={size} viewBox="0 0 24 24" aria-hidden>
            <Path d={STAR} fill={i < Math.round(value) ? svg.star : svg.control} />
          </Svg>
        );
        if (!onChange) return <View key={i}>{star}</View>;
        return (
          <Pressable
            key={i}
            role="radio"
            aria-checked={value === i + 1}
            accessibilityLabel={`${plural(i + 1, 'estrella')}: ${word(i + 1)}`}
            hitSlop={6}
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
export default function Reviews({
  tourId,
  summary,
  canWrite,
  onChange,
}: {
  tourId: string;
  summary: TourReviewsSummary | null | undefined;
  canWrite?: boolean;
  onChange: (summary: TourReviewsSummary) => void;
}) {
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
      toast(tr('Gracias por tu opinión.'));
      onChange(await getReviews(tourId));
    } catch (err) {
      toast(err);
    } finally {
      setSending(false);
    }
  }

  return (
    <View style={{ gap: 18 }}>
      <T variant="heading">{tr('Opiniones')}</T>
      {!summary && <Skeleton style={{ height: 80 }} />}
      {summary?.totalReviews === 0 && <T color="soft">{tr('Nadie ha opinado todavía.')}</T>}
      {summary && summary.totalReviews > 0 && (
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 14 }}>
          <T variant="hero" style={{ fontSize: 46 }}>{formatDecimal(summary.averageRating, 1)}</T>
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
            <T variant="small" color="soft">{word(rating) || tr('¿Cómo fue?')}</T>
          </View>
          {rating > 0 && (
            <>
              <Field label={tr('Cuéntalo (opcional)')} value={comment} onChangeText={setComment} multiline maxLength={1000} placeholder={tr('Qué te gustó, qué mejorarías…')} />
              <Button small title={tr('Publicar opinión')} loading={sending} onPress={send} style={{ alignSelf: 'flex-start' }} />
            </>
          )}
        </View>
      )}

      {summary?.reviews.map((review) => (
        <View key={review.id} style={styles.review}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
            <Avatar name={review.authorUsername} photo={review.authorPhoto} size={40} />
            <View style={{ flex: 1, minWidth: 0 }}>
              <T variant="strong" numberOfLines={1}>
                {review.authorUsername ? `@${review.authorUsername}` : tr('Cuenta eliminada')}
              </T>
              <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
                <Stars value={review.rating} size={16} />
                <T variant="small" color="soft">
                  {new Date(review.createdAt).toLocaleDateString(locale, { month: 'long', year: 'numeric' })}
                </T>
              </View>
            </View>
          </View>
          {review.comment && <T style={{ maxWidth: 680 }}>{review.comment}</T>}
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  form: { gap: 16, padding: 18, borderRadius: radius.lg, backgroundColor: colors.mist },
  review: { gap: 10, paddingTop: 18, borderTopWidth: 1, borderTopColor: colors.line },
});
