import { Image } from 'expo-image';
import { useState } from 'react';
import { Text, View } from 'react-native';
import { profilePhotoUrl } from '../api';
import { colors, fonts } from '../theme';

/** La foto de una persona, en redondo. Sin foto, o si no se puede cargar, la inicial de su nombre. */
export default function Avatar({
  name,
  photo,
  size = 46,
}: {
  name?: string | null;
  photo?: string | null;
  size?: number;
}) {
  const [broken, setBroken] = useState<string | null | undefined>(null); // la foto que ha fallado, para volver a intentarlo con otra
  const url = photo !== broken ? profilePhotoUrl(photo) : null;
  const round = { width: size, height: size, borderRadius: size / 2 };
  if (url) {
    return (
      <Image
        source={url}
        style={[round, { backgroundColor: colors.tint }]}
        contentFit="cover"
        transition={150}
        alt=""
        onError={() => setBroken(photo)}
      />
    );
  }
  return (
    <View style={[round, { alignItems: 'center', justifyContent: 'center', backgroundColor: colors.primary }]} aria-hidden>
      <Text style={{ fontFamily: fonts.bold, fontSize: size * 0.42, color: colors.onPrimary }}>
        {(name || '?').charAt(0).toUpperCase()}
      </Text>
    </View>
  );
}
