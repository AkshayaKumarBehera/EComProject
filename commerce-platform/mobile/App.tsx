import { SafeAreaView, StyleSheet, Text, View } from 'react-native';

/** Customer mobile-channel shell. Navigation and API clients are intentionally pending. */
export default function App() {
  return (
    <SafeAreaView style={styles.page}>
      <View>
        <Text style={styles.title}>Commerce Mobile</Text>
        <Text>Customer-channel skeleton — catalog, cart, and account journeys come next.</Text>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, justifyContent: 'center', padding: 24 },
  title: { fontSize: 24, fontWeight: '700', marginBottom: 8 },
});
