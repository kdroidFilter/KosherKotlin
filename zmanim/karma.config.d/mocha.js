// The comparisons with KosherJava take longer than the 2 seconds that Mocha allows
config.set({
    client: { mocha: { timeout: 120000 } },
    browserNoActivityTimeout: 180000,
});
