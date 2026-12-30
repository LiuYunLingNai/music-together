// Android host owns playback and track metadata; skip bundling the unused browser music-metadata worker.
export const initMetadataWorker = () => null;
export const parseEmbeddedMetadataAsync = async () => null;
export const hashLocalCoverBlobAsync = async () => null;
